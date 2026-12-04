#!/usr/bin/env python3
"""Restore online-compatible hero 1121-1124 and 2002 server rows."""

from __future__ import annotations

import argparse
import html
import importlib.util
import sys
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import Callable, Iterable


HERO_IDS = {1121, 1122, 1123, 1124, 2002}


def load_importer(client_root: Path):
    path = client_root / "Dev_Tools/skills/import-redalert-heroes/scripts/import_heroes.py"
    spec = importlib.util.spec_from_file_location("redalert_hero_importer", path)
    if spec is None or spec.loader is None:
        raise RuntimeError(f"cannot load hero importer: {path}")
    module = importlib.util.module_from_spec(spec)
    sys.modules[spec.name] = module
    spec.loader.exec_module(module)
    return module


def lua_records(importer, client_root: Path, table: str):
    path = client_root / f"Resource_Client/Res/lua/config/{table}.lua"
    return importer.parse_lua_table(path.read_text(encoding="utf-8-sig")).records


def xml_line(fields: dict[str, object], order: Iterable[str]) -> str:
    attrs = []
    for key in order:
        value = fields.get(key)
        if value is None or value == "":
            continue
        attrs.append(f'{key}="{html.escape(str(value), quote=True)}"')
    return "      <data " + " ".join(attrs) + " />"


def replace_rows(path: Path, remove: Callable[[dict[str, str]], bool], new_rows: list[str]) -> None:
    original = path.read_text(encoding="utf-8-sig")
    # Server tables are checked in with CRLF.  Path.read_text() performs
    # universal-newline translation on Windows, so write that convention
    # explicitly and avoid both LF-only churn and the old CRCRLF bug.
    newline = "\r\n"
    output: list[str] = []
    inserted = False
    for line in original.splitlines():
        stripped = line.strip()
        if stripped.startswith("<data "):
            attrs = ET.fromstring(stripped).attrib
            if remove(attrs):
                continue
        if stripped == "</root>" and not inserted:
            output.extend(new_rows)
            inserted = True
        output.append(line)
    with path.open("w", encoding="utf-8", newline="") as stream:
        stream.write(newline.join(output) + newline)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--server-root", type=Path, required=True)
    parser.add_argument("--client-root", type=Path, required=True)
    args = parser.parse_args()
    server = args.server_root.resolve()
    client = args.client_root.resolve()
    importer = load_importer(client)

    hero = lua_records(importer, client, "hero_conf")
    collect = lua_records(importer, client, "hero_collect_conf")
    star = lua_records(importer, client, "hero_star_level_conf")
    skill = lua_records(importer, client, "hero_skill_conf")
    soul_level = lua_records(importer, client, "hero_soul_level_conf")
    soul_skill = lua_records(importer, client, "hero_soul_skill_conf")
    soul_stage = lua_records(importer, client, "hero_soul_stage_conf")
    effects = lua_records(importer, client, "effectid_conf")

    hero_order = (
        "heroId", "heroname", "heroClass", "staffOfficer", "qualityColor", "iniStar",
        "iniLevel", "unlockPieces", "unlockCard", "exchangePiecesStar", "passiveSkill",
        "powerCoeff", "attrValueCoeff", "maxSkillBlanks", "soulOpen", "maxMilitary",
        "marchSelfAtkAttr", "marchSelfHpAttr", "maxLogistics", "officeSelfAtkAttr",
        "officeSelfHpAttr", "maxExclusiveTalent",
    )
    hero_rows = []
    for hero_id in sorted(HERO_IDS):
        fields = dict(hero[hero_id].fields)
        fields["heroname"] = {1121: "艾伦", 1122: "莱克莎", 1123: "雪拉", 1124: "莱因", 2002: "谭雅"}[hero_id]
        fields["maxMilitary"] = 9000
        if fields.get("staffOfficer") == 1:
            fields.update({
                "marchSelfAtkAttr": "2_37000,1_37000,4_37000,3_37000,6_37000,5_37000,8_37000,7_37000",
                "marchSelfHpAttr": "2_10000,1_10000,4_10000,3_10000,6_10000,5_10000,8_10000,7_10000",
                "maxLogistics": 9000,
                "officeSelfAtkAttr": "2_30000,1_30000,4_30000,3_30000,6_30000,5_30000,8_30000,7_30000",
                "officeSelfHpAttr": "2_30000,1_30000,4_30000,3_30000,6_30000,5_30000,8_30000,7_30000",
                "maxExclusiveTalent": 10000,
            })
        else:
            fields.update({
                "marchSelfAtkAttr": "2_60000,1_60000,4_60000,3_60000,6_60000,5_60000,8_60000,7_60000",
                "marchSelfHpAttr": "2_60000,1_60000,4_60000,3_60000,6_60000,5_60000,8_60000,7_60000",
            })
        hero_rows.append(xml_line(fields, hero_order))
    replace_rows(
        server / "xml/hero.xml",
        lambda row: int(row.get("heroId", 0)) in HERO_IDS,
        hero_rows,
    )

    collect_order = ("heroId", "refHeroIds", "levelEff", "starEff")
    collect_rows = [
        xml_line(collect[hero_id].fields, collect_order)
        for hero_id in sorted(HERO_IDS)
        if hero_id in collect
    ]
    replace_rows(
        server / "xml/hero_collect.xml",
        lambda row: int(row.get("heroId", 0)) in HERO_IDS,
        collect_rows,
    )

    star_order = (
        "id", "heroId", "starLevel", "stepLevel", "maxLevel", "maxSkillLevel",
        "piecesForNextLevel", "starPower", "starAttrValue",
    )
    star_records = [record for record in star.values() if record.fields.get("heroId") in HERO_IDS]
    replace_rows(
        server / "xml/hero_star_level.xml",
        lambda row: int(row.get("heroId", 0)) in HERO_IDS,
        [xml_line(record.fields, star_order) for record in sorted(star_records, key=lambda item: item.fields["id"])],
    )

    skill_order = (
        "skillId", "isTalentSkill", "skillType", "skillQuality", "officeId", "attrId",
        "staffOfficer", "effectList", "powerCoeff", "marchUsed", "proficiencyEffect",
        "proficiencyCdWorld", "proficiencyCdRaid", "proficiencyAuto",
    )
    skill_records = [record for key, record in skill.items() if isinstance(key, int) and key // 100 in HERO_IDS]
    replace_rows(
        server / "xml/hero_skill.xml",
        lambda row: int(row.get("skillId", 0)) // 100 in HERO_IDS,
        [xml_line(record.fields, skill_order) for record in sorted(skill_records, key=lambda item: item.fields["skillId"])],
    )

    for filename, records, order in (
        ("hero_soul_level.xml", soul_level, ("id", "hero", "stage", "level", "consumption", "power", "attr")),
        ("hero_soul_skill.xml", soul_skill, ("id", "hero", "level", "unlockStage", "attr")),
        ("hero_soul_stage.xml", soul_stage, ("id", "hero", "stage", "consumption", "power", "attr")),
    ):
        selected = [record for record in records.values() if record.fields.get("hero") in HERO_IDS]
        replace_rows(
            server / f"xml/{filename}",
            lambda row: int(row.get("hero", 0)) in HERO_IDS,
            [xml_line(record.fields, order) for record in sorted(selected, key=lambda item: item.fields["id"])],
        )

    item_rows = []
    for hero_id in sorted(HERO_IDS):
        item_rows.extend((
            xml_line({
                "id": 1000000 + hero_id, "itemType": 10, "pile_max": 999999,
                "cityLevel": 1, "use": 0, "useAll": 0, "sellPrice": 100,
                "exchangeItem": "30000_1000005_1",
            }, ("id", "itemType", "pile_max", "cityLevel", "use", "useAll", "sellPrice", "exchangeItem")),
            xml_line({
                "id": 1100000 + hero_id, "itemType": 11, "pile_max": 999999,
                "cityLevel": 1, "use": 0, "useAll": 0, "sellPrice": 3000,
                "resolveList": f"30000_{1000000 + hero_id}_10",
            }, ("id", "itemType", "pile_max", "cityLevel", "use", "useAll", "sellPrice", "resolveList")),
        ))
    item_ids = {1000000 + hero_id for hero_id in HERO_IDS} | {1100000 + hero_id for hero_id in HERO_IDS}
    replace_rows(
        server / "xml/item.xml",
        lambda row: int(row.get("id", 0)) in item_ids,
        item_rows,
    )

    referenced_effects = set()
    for record in skill_records:
        for field in ("effectList", "proficiencyEffect"):
            for value in str(record.fields.get(field, "")).split("|"):
                if value:
                    referenced_effects.add(int(value.split("_", 1)[0]))
    for record in soul_skill.values():
        if record.fields.get("hero") in HERO_IDS:
            for value in str(record.fields.get("attr", "")).split(","):
                if value:
                    referenced_effects.add(int(value.split("_", 1)[0]))
    effect_rows = [
        xml_line(
            effects[effect_id].fields if effect_id in effects else {
                "id": effect_id, "type": 1, "heroEffectImmBool": 0,
            },
            ("id", "type", "heroEffectImmBool"),
        )
        for effect_id in sorted(referenced_effects)
    ]
    replace_rows(
        server / "xml/effectid.xml",
        lambda row: int(row.get("id", 0)) in referenced_effects,
        effect_rows,
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
