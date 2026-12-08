import os
import pathlib
import re
import subprocess
import tempfile
import textwrap
import unittest
import xml.etree.ElementTree as ET


ROOT = pathlib.Path(__file__).resolve().parents[3]
SKILL_DIR = ROOT / "src/main/java/com/hawk/game/player/hero/skill"
EFFECT_DIR = ROOT / "src/main/java/com/hawk/game/battle/effect/impl"

# 保留线上英雄 ID：1121 艾伦 / 1122 莱克莎 / 1123 雪拉 / 1124 莱因。
HERO1121_CHECKERS = {
    "Checker12941.java": ("Type.ATK, Type.DEF, Type.HP", "EffType.HERO_12941"),
    "Checker12942.java": ("Type.ATK, Type.DEF, Type.HP", "EffType.HERO_12942"),
    "Checker12943.java": ("Type.REDUCE_HURT_PCT", "EffType.HERO_12943"),
    "Checker12944.java": ("Type.REDUCE_HURT_PCT", "EffType.HERO_12944"),
}
HERO1123_CHECKERS = {
    "Checker12995.java": ("Type.ATK, Type.DEF, Type.HP", "EffType.HERO_12995"),
    "Checker12996.java": ("Type.REDUCE_HURT_PCT", "EffType.HERO_12996"),
    "Checker12997.java": ("Type.SOLDIER_SKILL", "EffType.HERO_12997"),
}
HERO1124_CHECKERS = {
    "Checker12881.java": ("Type.ATK, Type.DEF, Type.HP", "EffType.HERO_12881"),
    "Checker12882.java": ("Type.HURT_PCT", "EffType.HERO_12882"),
    "Checker12883.java": ("Type.REDUCE_HURT_PCT", "EffType.HERO_12883"),
    "Checker12884.java": ("Type.REDUCE_HURT_PCT", "EffType.HERO_12884"),
}
HERO1125_CHECKERS = {
    "Checker13005.java": ("Type.SOLDIER_SKILL2", "EffType.HERO_13005"),
    "Checker13006.java": ("Type.SOLDIER_SKILL2", "EffType.HERO_13006"),
    "Checker13007.java": ("Type.SOLDIER_SKILL2", "EffType.HERO_13007"),
    "Checker13008.java": ("Type.SOLDIER_SKILL2", "EffType.HERO_13008"),
    "Checker13009.java": ("Type.SOLDIER_SKILL2", "EffType.HERO_13009"),
    "Checker13010.java": ("Type.SOLDIER_SKILL2", "EffType.HERO_13010"),
    "Checker13011.java": ("Type.SOLDIER_SKILL2", "EffType.HERO_13011"),
    "Checker13014.java": ("Type.SOLDIER_SKILL2", "EffType.HERO_13014"),
    "Checker13022.java": ("Type.SOLDIER_SKILL2", "EffType.HERO_13022"),
}
HERO2002_CHECKERS = {
    "Checker12901.java": ("Type.SOLDIER_SKILL2", "EffType.HERO_12901"),  # 猎杀指令（含魂技 12921）
    "Checker12902.java": ("Type.SOLDIER_SKILL2", "EffType.HERO_12902"),  # 战术指挥单兵种（含魂技 12922）
    "Checker12903.java": ("Type.SOLDIER_SKILL2", "EffType.HERO_12903"),  # 战术指挥集结增伤
    "Checker12904.java": ("Type.SOLDIER_SKILL2", "EffType.HERO_12904"),  # 战术指挥集结减伤
    "Checker12905.java": ("Type.SOLDIER_SKILL2", "EffType.HERO_12905"),  # 功勋授予
    "Checker12906.java": ("Type.SOLDIER_SKILL2", "EffType.HERO_12906"),  # 意志强化攻防血
    "Checker12907.java": ("Type.SOLDIER_SKILL2", "EffType.HERO_12907"),  # 意志强化减伤（12923 合并于 Hero2002Runtime）
    "Checker12911.java": ("Type.SOLDIER_SKILL2", "EffType.HERO_12911"),  # 战技熟练度
}

REGISTRATION_HARNESS = textwrap.dedent(
    """
    import com.hawk.game.battle.effect.BattleTupleType;
    import com.hawk.game.battle.effect.CheckerFactory;
    import com.hawk.game.battle.effect.IChecker;
    import com.hawk.game.player.hero.skill.HeroSkillFactory;
    import com.hawk.game.player.hero.skill.IHeroSkill;
    import com.hawk.game.protocol.Const.EffType;

    public class NewHeroSkillHarness {
        private static int failures;

        private static void check(boolean condition, String message) {
            if (!condition) {
                failures++;
                System.out.println("FAIL " + message);
            }
        }

        private static void expectChecker(BattleTupleType.Type tuple, EffType eff, String what) {
            boolean found = false;
            for (IChecker checker : CheckerFactory.getInstance().checkersMap(tuple)) {
                if (checker.effType() == eff) {
                    found = true;
                    break;
                }
            }
            check(found, "checker not registered: " + what + " (" + tuple + ", " + eff + ")");
        }

        private static void expectNotStandaloneChecker(EffType eff, String what) {
            for (BattleTupleType.Type tuple : BattleTupleType.Type.values()) {
                for (IChecker checker : CheckerFactory.getInstance().checkersMap(tuple)) {
                    if (checker.effType() == eff) {
                        check(false, "merged effect should not have standalone checker: " + what + " (" + tuple + ", " + eff + ")");
                        return;
                    }
                }
            }
        }

        private static void expectSkill(HeroSkillFactory factory, int skillId, String expected) {
            IHeroSkill skill = factory.createEmptySkill(skillId);
            check(skill != null && expected.equals(skill.getClass().getSimpleName()),
                    "skill " + skillId + " resolved to " + (skill == null ? "null" : skill.getClass().getSimpleName())
                            + ", expected " + expected);
        }

        public static void main(String[] args) throws Exception {
            new org.hawk.config.HawkConfigStorage(
                    (Class<? extends org.hawk.config.HawkConfigBase>) Class.forName("com.hawk.game.GsConfig"));
            org.hawk.config.HawkConfigManager.getInstance().setConfigRoot("");

            CheckerFactory.getInstance().init();
            HeroSkillFactory heroSkills = HeroSkillFactory.getInstance();

            expectSkill(heroSkills, 112101, "Skill1121");
            expectSkill(heroSkills, 112105, "Skill1121");
            expectSkill(heroSkills, 112201, "Skill1122");
            expectSkill(heroSkills, 112205, "Skill1122");
            expectSkill(heroSkills, 112301, "Skill1123");
            expectSkill(heroSkills, 112305, "Skill1123");
            expectSkill(heroSkills, 112401, "Skill1124");
            expectSkill(heroSkills, 112405, "Skill1124");
            expectSkill(heroSkills, 112501, "Skill1125");
            expectSkill(heroSkills, 112505, "Skill1125");
            expectSkill(heroSkills, 200201, "Skill2002");
            expectSkill(heroSkills, 200205, "Skill2002");
            expectSkill(heroSkills, 112001, "Skill1120");

            // 旧谭雅 1017 战技与荣耀谭雅 2002 隔离
            IHeroSkill legacyTanya = heroSkills.createEmptySkill(101701);
            check(legacyTanya == null || !"Skill2002".equals(legacyTanya.getClass().getSimpleName()),
                    "legacy Tanya 101701 must not resolve to Skill2002");

            // 1121 艾伦
            expectChecker(BattleTupleType.Type.ATK, EffType.HERO_12941, "艾伦 12941");
            expectChecker(BattleTupleType.Type.ATK, EffType.HERO_12942, "艾伦 12942");
            expectChecker(BattleTupleType.Type.REDUCE_HURT_PCT, EffType.HERO_12943, "艾伦 12943");
            expectChecker(BattleTupleType.Type.REDUCE_HURT_PCT, EffType.HERO_12944, "艾伦 12944");

            // 1122 莱克莎
            expectChecker(BattleTupleType.Type.REDUCE_HURT_PCT, EffType.HERO_12981, "莱克莎 12981");

            // 1123 雪拉
            expectChecker(BattleTupleType.Type.ATK, EffType.HERO_12995, "雪拉 12995");
            expectChecker(BattleTupleType.Type.REDUCE_HURT_PCT, EffType.HERO_12996, "雪拉 12996");
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL, EffType.HERO_12997, "雪拉 12997");

            // 1124 莱因
            expectChecker(BattleTupleType.Type.ATK, EffType.HERO_12881, "莱因 12881");
            expectChecker(BattleTupleType.Type.HURT_PCT, EffType.HERO_12882, "莱因 12882");
            expectChecker(BattleTupleType.Type.REDUCE_HURT_PCT, EffType.HERO_12883, "莱因 12883");
            expectChecker(BattleTupleType.Type.REDUCE_HURT_PCT, EffType.HERO_12884, "莱因 12884");

            // 1125 墨明 (zhibo 正式 runtime: SOLDIER_SKILL2 + HERO_13005~13022)
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.HERO_13005, "墨明 13005");
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.HERO_13006, "墨明 13006");
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.HERO_13007, "墨明 13007");
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.HERO_13008, "墨明战技减伤 13008");
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.HERO_13009, "墨明战技增伤 13009");
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.HERO_13010, "墨明军魂减伤 13010");
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.HERO_13011, "墨明军魂增伤 13011");
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.HERO_13014, "墨明 13014");
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.HERO_13022, "墨明 13022");

            // 2002 荣耀谭雅 (zhibo 正式 runtime: SOLDIER_SKILL2; 12921/12922/12923 合并至 Checker12901/12902/Hero2002Runtime)
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.HERO_12901, "谭雅猎杀指令 12901");
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.HERO_12902, "谭雅战术指挥 12902");
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.HERO_12903, "谭雅战术指挥集结增伤 12903");
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.HERO_12904, "谭雅战术指挥集结减伤 12904");
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.HERO_12905, "谭雅功勋授予 12905");
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.HERO_12906, "谭雅意志强化攻防血 12906");
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.HERO_12907, "谭雅意志强化减伤 12907");
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.HERO_12911, "谭雅战技减伤 12911");
            expectNotStandaloneChecker(EffType.HERO_12921, "谭雅魂技定点爆破 12921");
            expectNotStandaloneChecker(EffType.HERO_12922, "谭雅魂技特工小队 12922");
            expectNotStandaloneChecker(EffType.HERO_12923, "谭雅魂技特工网络 12923");

            expectChecker(BattleTupleType.Type.REDUCE_HURT_PCT, EffType.HERO_12841, "旧英雄 1120 未被影响");

            System.out.println(failures == 0 ? "RESULT OK" : "RESULT FAIL " + failures);
            System.exit(failures == 0 ? 0 : 1);
        }
    }
    """
)


def _skill_id_annotation_pattern(skill_ids):
    joined = r"\s*,\s*".join(str(sid) for sid in skill_ids)
    return re.compile(rf"@HeroSkill\s*\(\s*skillID\s*=\s*\{{\s*{joined}\s*\}}\s*\)")


class NewHeroSkillRuntimeTest(unittest.TestCase):
    """1121~1125 / 2002 全部英雄技能与作用号代码落地校验：类存在、枚举引用正确、启动扫描全量注册。"""

    def test_skill_classes_declare_expected_skill_ids(self):
        cases = {
            "Skill1122.java": (tuple(range(112201, 112206)), "HERO_12994"),
            "Skill1125.java": (tuple(range(112501, 112506)), "HERO_13015"),
            "Skill2002.java": (tuple(range(200201, 200206)), "HERO_12924"),
        }
        for name, (skill_ids, soul_effect) in cases.items():
            path = SKILL_DIR / name
            self.assertTrue(path.is_file(), f"{name} 未实现")
            source = path.read_text(encoding="utf-8")
            self.assertRegex(source, _skill_id_annotation_pattern(skill_ids), name)
            self.assertIn("getSoulEffVal(EffType." + soul_effect + ")", source, name)

        for staff_skill, skill_ids in (
            ("Skill1121.java", tuple(range(112101, 112106))),
            ("Skill1123.java", tuple(range(112301, 112306))),
            ("Skill1124.java", tuple(range(112401, 112406))),
        ):
            path = SKILL_DIR / staff_skill
            self.assertTrue(path.is_file(), f"{staff_skill} 未实现")
            source = path.read_text(encoding="utf-8")
            self.assertRegex(source, _skill_id_annotation_pattern(skill_ids), staff_skill)
            self.assertNotIn("getSoulEffVal", source, staff_skill)

    def test_checkers_exist_with_expected_tuple(self):
        groups = (
            (HERO1121_CHECKERS, EFFECT_DIR / "hero1121"),
            (HERO1123_CHECKERS, EFFECT_DIR / "hero1123"),
            (HERO1124_CHECKERS, EFFECT_DIR / "hero1124"),
            (HERO1125_CHECKERS, EFFECT_DIR / "hero1125"),
            (HERO2002_CHECKERS, EFFECT_DIR / "hero2002"),
        )
        for group, path in groups:
            for name, (tuple_type, eff_type) in group.items():
                checker = path / name
                self.assertTrue(checker.is_file(), f"{name} 未实现")
                source = checker.read_text(encoding="utf-8")
                self.assertIn(tuple_type, source, name)
                self.assertIn("effType = " + eff_type, source, name)

    def test_all_previously_missing_checkers_are_now_implemented(self):
        """正式 runtime 所需的全部独立 Checker 已齐备，12921/12922/12923 合并至 Checker12901/12902/Hero2002Runtime。"""
        required = {
            "Checker12901", "Checker12902", "Checker12903", "Checker12904",
            "Checker12905", "Checker12906", "Checker12907", "Checker12911",
            "Checker13005", "Checker13006", "Checker13007", "Checker13008",
            "Checker13009", "Checker13010", "Checker13011", "Checker13014", "Checker13022",
            "Checker12881", "Checker12882", "Checker12883", "Checker12884",
            "Checker12941", "Checker12942", "Checker12943", "Checker12944",
            "Checker12995", "Checker12996", "Checker12997",
        }
        existing = {path.stem for path in EFFECT_DIR.rglob("Checker*.java")}
        self.assertEqual(set(), required - existing)

        merged_checkers = {"Checker12921", "Checker12922", "Checker12923"}
        self.assertEqual(set(), merged_checkers & existing)

        hero2002_dir = EFFECT_DIR / "hero2002"
        self.assertIn("EffType.HERO_12921", (hero2002_dir / "Checker12901.java").read_text(encoding="utf-8"))
        self.assertIn("EffType.HERO_12922", (hero2002_dir / "Checker12902.java").read_text(encoding="utf-8"))
        self.assertIn("EffType.HERO_12923", (hero2002_dir / "Hero2002Runtime.java").read_text(encoding="utf-8"))

    def test_tanya_effect_mapping_matches_client_design_text(self):
        """谭雅 200201~200205 effectList 与当前配置及文案槽位一致，且与旧谭雅 1017 严格隔离。"""
        skills = {
            int(row.attrib["skillId"]): row.attrib
            for row in ET.parse(ROOT / "xml/hero_skill.xml").getroot().findall("data")
        }
        self.assertEqual(
            "1980_0_0.9|12901_0_1.08|12902_0_1.8|12903_0_0.024|12904_0_0.01|12905_0_0.036|12906_0_2.16|12907_0_0.1",
            skills[200201]["effectList"],
        )
        self.assertEqual("12911_0.24_300", skills[200201]["proficiencyEffect"])

        expected_slot_order = ["1980", "12901", "12902", "12903", "12904", "12905", "12906", "12907"]
        for skill_id in range(200201, 200206):
            slots = [item.split("_", 1)[0] for item in skills[skill_id]["effectList"].split("|")]
            self.assertEqual(expected_slot_order, slots, f"skillId={skill_id}")
            self.assertTrue(skills[skill_id]["proficiencyEffect"].startswith("12911_"), f"skillId={skill_id}")

        # 旧谭雅 1017 隔离检查
        self.assertEqual("1004_0_0.85|1012_0_0.85", skills[101701]["effectList"])
        self.assertIsNone(skills[101701].get("proficiencyEffect"))
        heroes = {
            int(row.attrib["heroId"]): row.attrib
            for row in ET.parse(ROOT / "xml/hero.xml").getroot().findall("data")
        }
        self.assertEqual("101701", heroes[1017]["passiveSkill"])
        self.assertEqual("200201,200202,200203,200204,200205", heroes[2002]["passiveSkill"])
        self.assertNotEqual(heroes[1017]["unlockPieces"], heroes[2002]["unlockPieces"])
        self.assertNotEqual(heroes[1017]["unlockCard"], heroes[2002]["unlockCard"])
        self.assertNotIn("101701", (SKILL_DIR / "Skill2002.java").read_text(encoding="utf-8"))

    def test_registration_is_closed(self):
        classpath = self._classpath()
        if classpath is None:
            self.skipTest("需要已编译的 GameServer（build/classes/java/main）与 gameprotocol.jar")

        sources = [
            SKILL_DIR / "Skill1121.java",
            SKILL_DIR / "Skill1122.java",
            SKILL_DIR / "Skill1123.java",
            SKILL_DIR / "Skill1124.java",
            SKILL_DIR / "Skill1125.java",
            SKILL_DIR / "Skill2002.java",
        ]
        for folder in ("hero1121", "hero1122", "hero1123", "hero1124", "hero1125", "hero2002"):
            sources += sorted((EFFECT_DIR / folder).glob("*.java"))

        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = pathlib.Path(tmp)
            harness = tmp_path / "NewHeroSkillHarness.java"
            harness.write_text(REGISTRATION_HARNESS, encoding="utf-8")
            subprocess.run(
                ["javac", "-nowarn", "-encoding", "UTF-8", "-proc:none",
                 "-cp", classpath, "-d", str(tmp_path)] + [str(s) for s in sources] + [str(harness)],
                check=True, capture_output=True, text=True, encoding="utf-8", errors="replace",
            )
            result = subprocess.run(
                ["java", "-cp", str(tmp_path) + os.pathsep + classpath, "NewHeroSkillHarness"],
                capture_output=True, text=True, encoding="utf-8", errors="replace", cwd=str(ROOT),
            )
            output = "\n".join(line for line in (result.stdout + result.stderr).splitlines()
                               if "RESULT" in line or "FAIL" in line)
            self.assertEqual(0, result.returncode, "新英雄战技注册校验失败:\n" + output)
            self.assertIn("RESULT OK", result.stdout)

    @staticmethod
    def _classpath():
        parts = []
        compiled = ROOT / "build/classes/java/main"
        protocol = ROOT / "lib/gameprotocol.jar"
        if not compiled.is_dir() or not protocol.is_file():
            return None
        parts.append(str(compiled))
        parts.append(str(protocol))
        for pattern in ("../HawkEngine/lib/*.jar", "../Publish/lib/gamelib.jar",
                        "../Publish/lib/gameactivity.jar", "../Publish/lib/gamelog.jar",
                        "lib/*.jar"):
            parts.extend(str(p) for p in sorted(ROOT.glob(pattern)))
        return os.pathsep.join(parts)


if __name__ == "__main__":
    unittest.main(verbosity=2)
