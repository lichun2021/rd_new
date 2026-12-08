import os
import re
import shutil
import subprocess
import unittest
from pathlib import Path


REQUIRED_EFFECTS = {
    **{f"HERO_{effect_id}": effect_id for effect_id in range(12881, 12885)},
    **{f"HERO_{effect_id}": effect_id for effect_id in range(12941, 12945)},
    **{f"HERO_{effect_id}": effect_id for effect_id in range(12961, 12971)},
    "HERO_12981": 12981,
    **{f"HERO_{effect_id}": effect_id for effect_id in range(12991, 12998)},
    # WP1: 荣耀谭雅 2002 (skill/proficiency/soul)
    **{f"HERO_{effect_id}": effect_id for effect_id in range(12901, 12908)},
    "HERO_12911": 12911,
    **{f"HERO_{effect_id}": effect_id for effect_id in range(12921, 12925)},
    # WP1: 墨明 1125 (skill/proficiency/soul/mirror)
    **{f"HERO_{effect_id}": effect_id for effect_id in range(13005, 13012)},
    "HERO_13014": 13014,
    "HERO_13015": 13015,
    "HERO_13022": 13022,
    # WP6: 超武 1011 / 2010
    "SW_1011_DAMAGE_RATE": 13003,
    "SW_1011_OUTGOING_REDUCTION": 13004,
    "SW_2010_INCOMING_REDUCTION": 13012,
    "SW_2010_ATTACKER_REDUCTION": 13013,
    # WP4: 梦幻岛 7 个专属战斗作用号
    "HOME_10101_DAMAGE_OUTNUMBER": 10101,
    "HOME_10106_MECH_REDUCTION": 10106,
    "HOME_10114_SHIELD_ATK": 10114,
    "HOME_10115_SHIELD_DEF_HP": 10115,
    "HOME_10116_SHIELD_TEAM_ATK": 10116,
    "HOME_10118_NO_SHIELD_DAMAGE": 10118,
    "HOME_10119_NO_SHIELD_ATK": 10119,
}

REMOVED_LEGACY_HOMELAND_NAMES = (
    "EFF_10101",
    "EFF_10106",
    "EFF_10114",
    "EFF_10115",
    "EFF_10116",
    "EFF_10118",
)

LEGACY_COMPATIBILITY_EFFECTS = {
    "EFF_2211": 2211,
    "EFF_11089": 11089,
    "EFF_12773": 12773,
    "EFF_12811": 12811,
}


class HeroProtocolArtifactTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.repo = Path(__file__).resolve().parents[3]
        cls.protocol_jar = Path(
            os.environ.get("GAMEPROTOCOL_JAR", cls.repo / "lib" / "gameprotocol.jar")
        )
        cls.const_proto = cls.repo / "Code_Proto" / "1.4.109" / "Const.proto"
        cls._javap_output = None

    @classmethod
    def _disassemble_eff_type(cls):
        if cls._javap_output is None:
            javap = shutil.which("javap")
            if javap is None:
                return None
            result = subprocess.run(
                [
                    javap,
                    "-classpath",
                    str(cls.protocol_jar),
                    "-c",
                    "com.hawk.game.protocol.Const$EffType",
                ],
                check=True,
                capture_output=True,
                text=True,
            )
            cls._javap_output = result.stdout
        return cls._javap_output

    def test_runtime_protocol_jar_is_present(self):
        self.assertTrue(
            self.protocol_jar.is_file(),
            "lib/gameprotocol.jar is required by the GameServer runtime manifest",
        )

    def test_const_proto_declares_required_effect_ids(self):
        self.assertTrue(self.const_proto.is_file(), f"missing {self.const_proto}")
        proto_text = self.const_proto.read_text(encoding="utf-8", errors="replace")
        for name, effect_id in REQUIRED_EFFECTS.items():
            self.assertRegex(
                proto_text,
                re.compile(rf"\b{name}\s*=\s*{effect_id}\s*;"),
                f"{name}={effect_id} missing in {self.const_proto}",
            )
        for obsolete in REMOVED_LEGACY_HOMELAND_NAMES:
            self.assertNotRegex(
                proto_text,
                re.compile(rf"\b{obsolete}\s*="),
                f"obsolete enum {obsolete} should not remain in {self.const_proto}",
            )

    def test_required_effect_ids_are_in_runtime_enum(self):
        self.assertTrue(self.protocol_jar.is_file(), "runtime protocol JAR is missing")
        bytecode = self._disassemble_eff_type()
        self.assertIsNotNone(bytecode, "a JDK with javap is required for protocol verification")

        for name, effect_id in REQUIRED_EFFECTS.items():
            pattern = (
                rf"String {name}\b(?:(?!putstatic).)*?"
                rf"sipush\s+{effect_id}\b(?:(?!putstatic).)*?putstatic[^\n]*Field {name}:"
            )
            self.assertRegex(bytecode, re.compile(pattern, re.DOTALL), name)

        for obsolete in REMOVED_LEGACY_HOMELAND_NAMES:
            self.assertNotRegex(
                bytecode,
                re.compile(rf"Field {obsolete}:"),
                f"obsolete enum {obsolete} should not remain in runtime jar",
            )

    def test_legacy_effect_ids_remain_in_runtime_enum(self):
        self.assertTrue(self.protocol_jar.is_file(), "runtime protocol JAR is missing")
        bytecode = self._disassemble_eff_type()
        self.assertIsNotNone(bytecode, "a JDK with javap is required for protocol verification")

        for name, effect_id in LEGACY_COMPATIBILITY_EFFECTS.items():
            pattern = (
                rf"String {name}\b(?:(?!putstatic).)*?"
                rf"sipush\s+{effect_id}\b(?:(?!putstatic).)*?putstatic[^\n]*Field {name}:"
            )
            self.assertRegex(bytecode, re.compile(pattern, re.DOTALL), name)


if __name__ == "__main__":
    unittest.main(verbosity=2)
