import os
import re
import subprocess
import tempfile
import textwrap
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path


HEROES = {1125: "墨明", 2002: "荣耀谭雅"}
DRESS_IDS = (
    2381, 2382, 2383, 2384, 2385,  # 城堡装扮
    1158, 1159,                    # 铭牌
    2502, 2503,                    # 签名
    1094, 1095, 1096, 1097,        # 称号
    534,                           # 挂件
    652, 653, 654, 655, 656,       # 护卫
    357, 359, 360, 361,            # 行军
)
HOMELAND_BUILD_TYPES = tuple(range(1028, 1063))
EXPECTED_HERO_ROWS = {
    "hero.xml": 1,
    "hero_collect.xml": 1,
    "hero_star_level.xml": 21,
    "hero_skill.xml": 5,
    "hero_soul_stage.xml": 6,
    "hero_soul_skill.xml": 6,
    "hero_soul_level.xml": 300,
}

SOLDIER_ORDER = (2, 1, 4, 3, 6, 5, 8, 7)


def _uniform_attr(val: int) -> str:
    return ",".join(f"{soldier_type}_{val}" for soldier_type in SOLDIER_ORDER)


ZERO_ATTR = _uniform_attr(0)
EXPECTED_ANNIVERSARY_BUILD_ATTRS = {
    1055: (ZERO_ATTR, ZERO_ATTR, _uniform_attr(200)),
    1056: (ZERO_ATTR, ZERO_ATTR, _uniform_attr(200)),
    1057: (ZERO_ATTR, ZERO_ATTR, _uniform_attr(200)),
    1058: (ZERO_ATTR, ZERO_ATTR, _uniform_attr(200)),
    1059: (ZERO_ATTR, ZERO_ATTR, _uniform_attr(200)),
    1060: (ZERO_ATTR, ZERO_ATTR, ZERO_ATTR),
    1061: (ZERO_ATTR, _uniform_attr(100), ZERO_ATTR),
    1062: (_uniform_attr(100), ZERO_ATTR, ZERO_ATTR),
}

HOMELAND_JVM_HARNESS = textwrap.dedent(
    """
    import org.hawk.config.HawkConfigBase;
    import org.hawk.config.HawkConfigManager;
    import org.hawk.config.HawkConfigStorage;
    import com.hawk.game.battle.BattleSoldier;
    import com.hawk.game.battle.BattleSoldier_1;
    import com.hawk.game.battle.effect.impl.homeland.authored.HomelandAuthoredRuntime;
    import com.hawk.game.module.homeland.cfg.HomeLandBuildingTypeCfg;
    import com.hawk.game.protocol.Const.SoldierType;

    public class HomelandRuntimeHarness {
        private static int failures;

        private static void check(boolean condition, String message) {
            if (!condition) {
                failures++;
                System.out.println("FAIL " + message);
            }
        }

        private static BattleSoldier stubSoldier(final int freeCnt, final int shadowCnt, final int shadowDead, final boolean attackable) {
            return new BattleSoldier_1() {
                @Override public SoldierType getType() { return SoldierType.TANK_SOLDIER_1; }
                @Override public String getPlayerId() { return "p-homeland-test"; }
                @Override public int getFreeCnt() { return freeCnt; }
                @Override public int getShadowCnt() { return shadowCnt; }
                @Override public int getShadowDead() { return shadowDead; }
                @Override public boolean canBeAttack() { return attackable; }
            };
        }

        public static void main(String[] args) throws Exception {
            new HawkConfigStorage((Class<? extends HawkConfigBase>) Class.forName("com.hawk.game.GsConfig"));
            HawkConfigManager.getInstance().setConfigRoot("");
            HawkConfigStorage buildTypeStorage = new HawkConfigStorage(HomeLandBuildingTypeCfg.class);

            for (int buildType = 1028; buildType <= 1062; buildType++) {
                HomeLandBuildingTypeCfg cfg = buildTypeStorage.getConfigByKey(buildType);
                check(cfg != null, "HomeLandBuildingTypeCfg missing: " + buildType);
            }
            for (int buildType = 1055; buildType <= 1059; buildType++) {
                HomeLandBuildingTypeCfg cfg = buildTypeStorage.getConfigByKey(buildType);
                for (int s = 1; s <= 8; s++) {
                    check(cfg.getShdAttr(s) == 200 && cfg.getAtkAttr(s) == 0 && cfg.getHpAttr(s) == 0,
                            "buildType " + buildType + " soldier " + s + " shd/atk/hp mismatch");
                }
            }
            HomeLandBuildingTypeCfg cfg1060 = buildTypeStorage.getConfigByKey(1060);
            HomeLandBuildingTypeCfg cfg1061 = buildTypeStorage.getConfigByKey(1061);
            HomeLandBuildingTypeCfg cfg1062 = buildTypeStorage.getConfigByKey(1062);
            for (int s = 1; s <= 8; s++) {
                check(cfg1060.getAtkAttr(s) == 0 && cfg1060.getHpAttr(s) == 0 && cfg1060.getShdAttr(s) == 0,
                        "buildType 1060 soldier " + s + " must be 0/0/0");
                check(cfg1061.getAtkAttr(s) == 0 && cfg1061.getHpAttr(s) == 100 && cfg1061.getShdAttr(s) == 0,
                        "buildType 1061 soldier " + s + " must be 0/100/0");
                check(cfg1062.getAtkAttr(s) == 100 && cfg1062.getHpAttr(s) == 0 && cfg1062.getShdAttr(s) == 0,
                        "buildType 1062 soldier " + s + " must be 100/0/0");
            }

            // livingReal regression: shadowDead must be subtracted from shadowCnt
            check(HomelandAuthoredRuntime.livingReal(stubSoldier(100, 100, 50, true)),
                    "livingReal should be true when 50 real soldiers remain after 50 shadows died");
            check(!HomelandAuthoredRuntime.livingReal(stubSoldier(50, 100, 50, true)),
                    "livingReal should be false when only 50 living shadows remain");
            check(HomelandAuthoredRuntime.livingReal(stubSoldier(20, 100, 120, true)),
                    "livingReal should clamp negative living shadow count to 0");
            check(!HomelandAuthoredRuntime.livingReal(stubSoldier(20, 0, 0, false)),
                    "livingReal should be false when soldier cannot be attacked");

            System.out.println(failures == 0 ? "RESULT OK" : "RESULT FAIL " + failures);
            System.exit(failures == 0 ? 0 : 1);
        }
    }
    """
)


def rows(xml_root: Path, name: str):
    return ET.parse(xml_root / name).getroot().findall("data")


def effect_ids(value: str):
    for item in re.split(r"[|,]", value or ""):
        if item:
            yield int(item.split("_", 1)[0])


def item_ids(value: str):
    return {int(m) for m in re.findall(r"30000_(\d+)_", value or "")}


class Client1111ConfigClosureTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.repo = Path(__file__).resolve().parents[3]
        cls.xml_root = cls.repo / "xml"
        cls.items = {int(r.attrib["id"]) for r in rows(cls.xml_root, "item.xml")}
        cls.effects = {int(r.attrib["id"]) for r in rows(cls.xml_root, "effectid.xml")}

    def test_new_heroes_have_complete_rows(self):
        heroes = {int(r.attrib["heroId"]): r.attrib for r in rows(self.xml_root, "hero.xml")}
        for hero_id, expected_name in HEROES.items():
            self.assertEqual(expected_name, heroes[hero_id]["heroname"], f"hero {hero_id} name")

        for name, expected in EXPECTED_HERO_ROWS.items():
            for hero_id in HEROES:
                count = 0
                for row in rows(self.xml_root, name):
                    attrs = row.attrib
                    if name == "hero_skill.xml":
                        owner = int(attrs["skillId"]) // 100
                    elif name.startswith("hero_soul_"):
                        owner = int(attrs["hero"])
                    else:
                        owner = int(attrs["heroId"])
                    count += owner == hero_id
                self.assertEqual(expected, count, f"{name} hero {hero_id}")

    def test_new_hero_items_and_effects_resolve(self):
        for row in rows(self.xml_root, "hero.xml"):
            if int(row.attrib["heroId"]) in HEROES:
                for field in ("unlockPieces", "unlockCard"):
                    self.assertTrue(item_ids(row.attrib[field]) <= self.items, row.attrib[field])
        referenced = set()
        for row in rows(self.xml_root, "hero_skill.xml"):
            if int(row.attrib["skillId"]) // 100 in HEROES:
                referenced.update(effect_ids(row.attrib.get("effectList")))
                referenced.update(effect_ids(row.attrib.get("proficiencyEffect")))
        for row in rows(self.xml_root, "hero_soul_skill.xml"):
            if int(row.attrib["hero"]) in HEROES:
                referenced.update(effect_ids(row.attrib.get("attr")))
        self.assertEqual(set(), referenced - self.effects)

    def test_hero_rise_fragments_for_1125_and_2002(self):
        frags_by_hero = {1125: [], 2002: []}
        for row in rows(self.xml_root, "hero_rise_fragments.xml"):
            hid = int(row.attrib["heroId"])
            if hid in frags_by_hero:
                frags_by_hero[hid].append(row.attrib)

        self.assertEqual(200, len(frags_by_hero[1125]))
        self.assertEqual(0, len(frags_by_hero[2002]))

        frag_ids_1125 = {int(r["id"]) for r in frags_by_hero[1125]}
        for row in frags_by_hero[1125]:
            if row.get("frontTech"):
                self.assertIn(int(row["frontTech"]), frag_ids_1125, row["id"])
            self.assertTrue(item_ids(row.get("techCost")) <= self.items, row["id"])
            self.assertTrue(set(effect_ids(row.get("techEffect"))) <= self.effects, row["id"])

    def test_dresses_have_model_tool_and_coupon(self):
        models = {int(r.attrib["dressId"]) for r in rows(self.xml_root, "world_dress_model.xml")}
        tools = rows(self.xml_root, "world_dress.xml")
        for dress_id in DRESS_IDS:
            self.assertIn(dress_id, models, f"world_dress_model {dress_id}")
            own = [t for t in tools if int(t.attrib["dressId"]) == dress_id]
            self.assertTrue(own, f"world_dress {dress_id}")
            for tool in own:
                self.assertIn(int(tool.attrib["item"]), self.items, f"coupon item for {tool.attrib['id']}")

    def test_dress_sets_reference_existing_dresses(self):
        models = {int(r.attrib["dressId"]) for r in rows(self.xml_root, "world_dress_model.xml")}
        for row in rows(self.xml_root, "world_dress_group.xml"):
            ids = {int(x) for x in row.attrib["dressIds"].split(",")}
            self.assertEqual(set(), ids - models, f"group {row.attrib['groupId']}")

    def test_luxury_dress_and_commander_image(self):
        highend = {int(r.attrib["id"]): r.attrib for r in rows(self.xml_root, "world_highend_dress.xml")}
        skills = {int(r.attrib["id"]) for r in rows(self.xml_root, "skill.xml")}
        self.assertEqual("2382", highend[1002]["dressId"])
        for key in ("luxuryPassiveSkills", "luxuryActiveSkills"):
            self.assertIn(int(highend[1002][key]), skills)
        shows = {int(r.attrib["id"]): r.attrib for r in rows(self.xml_root, "player_show.xml")}
        self.assertEqual("2382000", shows[701022]["luxuryDressID"])
        tools = {int(r.attrib["id"]) for r in rows(self.xml_root, "world_dress.xml")}
        self.assertIn(2382000, tools)

    def test_homeland_buildings_resolve(self):
        self.assertEqual(35, len(HOMELAND_BUILD_TYPES))
        types = {int(r.attrib["buildType"]): r.attrib for r in rows(self.xml_root, "homeland_build_type.xml")}
        builds = rows(self.xml_root, "homeland_build.xml")
        level1_by_type = {}
        for build_type in HOMELAND_BUILD_TYPES:
            self.assertIn(build_type, types)
            own = [b for b in builds if int(b.attrib["buildType"]) == build_type]
            self.assertEqual(12, len(own), f"homeland_build type {build_type}")
            for build in own:
                if build.attrib.get("buildLevel") == "1":
                    level1_by_type[build_type] = build.attrib
                for field in ("buildCost", "buildSplit", "buildRecovery"):
                    self.assertTrue(item_ids(build.attrib.get(field)) <= self.items, f"{build.attrib['buildId']} {field}")
                self.assertTrue(set(effect_ids(build.attrib.get("attr"))) <= self.effects, build.attrib["buildId"])

        attr_pattern = re.compile(r"^2_\d+,1_\d+,4_\d+,3_\d+,6_\d+,5_\d+,8_\d+,7_\d+$")
        for build_type in HOMELAND_BUILD_TYPES:
            type_row = types[build_type]
            for col in ("atkAttr", "hpAttr", "shdAttr"):
                self.assertIn(col, type_row, f"homeland_build_type {build_type} missing {col}")
                self.assertRegex(type_row[col], attr_pattern, f"homeland_build_type {build_type} {col}")

            lvl1_attr = level1_by_type[build_type].get("attr", "")
            if build_type in EXPECTED_ANNIVERSARY_BUILD_ATTRS:
                exp_atk, exp_hp, exp_shd = EXPECTED_ANNIVERSARY_BUILD_ATTRS[build_type]
                self.assertEqual(exp_atk, type_row["atkAttr"], f"{build_type} atkAttr")
                self.assertEqual(exp_hp, type_row["hpAttr"], f"{build_type} hpAttr")
                self.assertEqual(exp_shd, type_row["shdAttr"], f"{build_type} shdAttr")
            elif lvl1_attr.startswith("11070_200"):
                self.assertEqual(_uniform_attr(200), type_row["shdAttr"], f"{build_type} shdAttr")
            else:
                self.assertEqual(ZERO_ATTR, type_row["shdAttr"], f"{build_type} shdAttr")

        for row in rows(self.xml_root, "homeland_recovery_shop.xml"):
            self.assertTrue(item_ids(row.attrib["gainItem"]) <= self.items, row.attrib["id"])

    def test_homeland_runtime_and_module_code_contracts(self):
        runtime_src = (
            self.repo / "src/main/java/com/hawk/game/battle/effect/impl/homeland/authored/HomelandAuthoredRuntime.java"
        ).read_text(encoding="utf-8")
        self.assertIn(
            "(long) s.getFreeCnt() - Math.max(0L, (long) s.getShadowCnt() - s.getShadowDead()) > 0",
            runtime_src,
            "HomelandAuthoredRuntime.livingReal must deduct dead shadows from shadowCnt",
        )
        self.assertNotIn("(long) s.getFreeCnt() - s.getShadowCnt() > 0", runtime_src)

        module_src = (
            self.repo / "src/main/java/com/hawk/game/module/homeland/PlayerHomeLandModule.java"
        ).read_text(encoding="utf-8")
        move_match = re.search(
            r"public void moveBuild\(.*?\)\s*\{(?P<body>.*?)^    \}",
            module_src,
            re.DOTALL | re.MULTILINE,
        )
        self.assertIsNotNone(move_match, "moveBuild method not found")
        can_move_match = re.search(
            r"if\s*\(\s*!map\.canMove\s*\(\s*posX\s*,\s*posY\s*,\s*build\s*\)\s*\)\s*\{(?P<branch>.*?)^        \}",
            move_match.group("body"),
            re.DOTALL | re.MULTILINE,
        )
        self.assertIsNotNone(can_move_match, "moveBuild !map.canMove branch not found")
        branch = can_move_match.group("branch")
        add_vp_pos = branch.find("map.addViewPoint(build);")
        err_pos = branch.find("HOME_LAND_INVALID_POS")
        self.assertGreaterEqual(add_vp_pos, 0, "moveBuild must call map.addViewPoint(build) when canMove fails")
        self.assertGreater(err_pos, add_vp_pos, "map.addViewPoint(build) must happen before sending HOME_LAND_INVALID_POS")

        theme_match = re.search(
            r"public boolean onChangeTheme\(.*?\)\s*\{(?P<body>.*?)^    \}",
            module_src,
            re.DOTALL | re.MULTILINE,
        )
        self.assertIsNotNone(theme_match, "onChangeTheme method not found")
        theme_body = theme_match.group("body")
        self.assertIn("component.getThemeComp().getThemeList().contains(theme)", theme_body)
        self.assertNotIn("getLikeComp().getDailyLikeList().containsKey(theme)", theme_body)

        comp_src = (
            self.repo / "src/main/java/com/hawk/game/module/homeland/entity/HomeLandComponent.java"
        ).read_text(encoding="utf-8")
        sync_match = re.search(
            r"public void syncEffectHomeLand\(\s*\)\s*\{(?P<body>.*?)^    \}",
            comp_src,
            re.DOTALL | re.MULTILINE,
        )
        self.assertIsNotNone(sync_match, "syncEffectHomeLand method not found")
        sync_body = sync_match.group("body")
        old_pos = sync_body.find("effectMap.keySet()")
        reload_pos = sync_body.find("loadEffectVal()")
        new_pos = sync_body.find("effectMap.keySet()", reload_pos)
        self.assertGreaterEqual(old_pos, 0, "syncEffectHomeLand must collect previous effectMap keys")
        self.assertGreater(reload_pos, old_pos, "previous effectMap keys must be collected before loadEffectVal()")
        self.assertGreater(new_pos, reload_pos, "new effectMap keys must be merged after loadEffectVal()")
        self.assertIn("syncEffect(", sync_body)

    def test_homeland_jvm_runtime_and_config_behavior(self):
        classpath = self._classpath()
        if classpath is None:
            self.skipTest("需要已编译的 GameServer（build/classes/java/main）与 gameprotocol.jar")

        sources = [
            self.repo / "src/main/java/com/hawk/game/battle/effect/impl/homeland/authored/HomelandAuthoredRuntime.java",
            self.repo / "src/main/java/com/hawk/game/module/homeland/PlayerHomeLandModule.java",
            self.repo / "src/main/java/com/hawk/game/module/homeland/entity/HomeLandComponent.java",
        ]
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            harness = tmp_path / "HomelandRuntimeHarness.java"
            harness.write_text(HOMELAND_JVM_HARNESS, encoding="utf-8")
            subprocess.run(
                ["javac", "-nowarn", "-encoding", "UTF-8", "-proc:none",
                 "-cp", classpath, "-d", str(tmp_path)] + [str(s) for s in sources] + [str(harness)],
                check=True, capture_output=True, text=True, encoding="utf-8", errors="replace",
            )
            result = subprocess.run(
                ["java", "-cp", str(tmp_path) + os.pathsep + classpath, "HomelandRuntimeHarness"],
                capture_output=True, text=True, encoding="utf-8", errors="replace", cwd=str(self.repo),
            )
            output = "\n".join(line for line in (result.stdout + result.stderr).splitlines()
                               if "RESULT" in line or "FAIL" in line)
            self.assertEqual(0, result.returncode, "梦幻岛配置与运行时校验失败:\n" + output)
            self.assertIn("RESULT OK", result.stdout)

    @classmethod
    def _classpath(cls):
        compiled = cls.repo / "build/classes/java/main"
        protocol = cls.repo / "lib/gameprotocol.jar"
        if not compiled.is_dir() or not protocol.is_file():
            return None
        parts = [str(compiled), str(protocol)]
        for pattern in ("../HawkEngine/lib/*.jar", "../Publish/lib/gamelib.jar",
                        "../Publish/lib/gameactivity.jar", "../Publish/lib/gamelog.jar",
                        "lib/*.jar"):
            parts.extend(str(p) for p in sorted(cls.repo.glob(pattern)))
        return os.pathsep.join(parts)


if __name__ == "__main__":
    unittest.main(verbosity=2)
