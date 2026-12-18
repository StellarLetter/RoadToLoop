#!/usr/bin/env python3
"""Generate the data/roadtoloop/recipe/brewing/*.json files for the custom potions.

Keep the tables below in sync with PotionKind.java / ModPotions.java. Run from the
repository root:  python tools/generate_potion_recipes.py
"""

from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT_DIR = ROOT / "src" / "main" / "resources" / "data" / "roadtoloop" / "recipe" / "brewing"

# kind -> definition. Durations mirror PotionKind.
KINDS = {
    "reach": {"ingredient": "minecraft:echo_shard", "marker": 0, "base": 1800, "long": 4200, "color": 0x3FC7E8},
    "fake_wings": {"ingredient": "minecraft:feather", "marker": 1, "base": 3600, "long": 9600, "color": 0xE8E8F0},
    "danger": {"ingredient": "minecraft:bone_meal", "marker": 2, "base": 1800, "long": 4200, "color": 0xB33A3A},
    "peace": {"marker": 3, "base": 1800, "long": 4200, "color": 0x7ED957},
    "glow": {"ingredient": "minecraft:glow_berries", "marker": 4, "base": 3600, "long": 9600, "color": 0xFFE066},
    "mark": {"ingredient": "minecraft:glow_ink_sac", "marker": 5, "base": 1800, "long": 4200, "color": 0x9D6BFF},
    "scales": {"ingredient": "minecraft:armadillo_scute", "effect": "absorption", "base": (3600, 0), "strong": (3600, 1), "color": 0xC9A66B},
    "saturation": {"ingredient": "minecraft:honey_bottle", "effect": "saturation", "base": (1, 19), "color": 0xF5A623},
}

ZH_NAMES = {
    "reach": "念力", "fake_wings": "伪翼", "danger": "危险", "peace": "和平",
    "glow": "发光", "mark": "标记", "scales": "鳞甲", "saturation": "饱和",
}

FORM_ITEMS = {"potion": "minecraft:potion", "splash": "minecraft:splash_potion", "lingering": "minecraft:lingering_potion"}
FORM_SUFFIX = {"potion": "", "splash": ".splash", "lingering": ".lingering"}
FORM_ZH_PREFIX = {"potion": "", "splash": "喷溅型", "lingering": "滞留型"}


def versions(kind: str) -> list[str]:
    spec = KINDS[kind]
    result = []
    if "base" in spec:
        result.append("base")
    if spec.get("long"):
        result.append("long")
    if spec.get("strong"):
        result.append("strong")
    return result


def duration(spec: dict, version: str) -> int:
    if "effect" in spec:
        return spec[version][0]
    if version == "base":
        return spec["base"]
    if version == "long":
        return spec["long"]
    raise ValueError(f"{version} has no duration")


def effects(kind: str, version: str) -> list[dict]:
    spec = KINDS[kind]
    if "effect" in spec:
        ticks, amplifier = spec[version]
        return [{"id": "minecraft:" + spec["effect"], "duration": ticks, "amplifier": amplifier}]
    ticks = duration(spec, version)
    result = [{
        "id": "minecraft:luck",
        "amplifier": spec["marker"],
        "duration": ticks,
        "ambient": False,
        "show_particles": False,
        "show_icon": False,
    }]
    if kind == "glow":
        result.append({"id": "minecraft:glowing", "duration": ticks})
    return result


def output(kind: str, version: str, form: str) -> dict:
    components = {
        "minecraft:custom_name": {
            "translate": f"item.roadtoloop.potion.{kind}{FORM_SUFFIX[form]}",
            "fallback": f"{FORM_ZH_PREFIX[form]}{ZH_NAMES[kind]}药水",
        },
        "minecraft:potion_contents": {
            "custom_color": 0xFF000000 | KINDS[kind]["color"],
            "custom_effects": effects(kind, version),
        },
    }
    return {"id": FORM_ITEMS[form], "components": components}


def input_stack(kind: str, version: str, form: str) -> dict:
    spec = KINDS[kind]
    if "effect" in spec:
        ticks, amplifier = spec[version]
        predicate = {"contains": [{"minecraft:" + spec["effect"]: {"amplifier": amplifier, "duration": ticks}}], "size": 1}
    else:
        ticks = duration(spec, version)
        contains = [{"minecraft:luck": {"amplifier": spec["marker"], "duration": ticks}}]
        size = 1
        if kind == "glow":
            contains.append({"minecraft:glowing": {"amplifier": 0, "duration": ticks}})
            size = 2
        predicate = {"contains": contains, "size": size}
    return {"item": FORM_ITEMS[form], "potion_contents": {"effects": predicate}}


def awkward_input() -> dict:
    return {"item": "minecraft:potion", "potion_contents": {"potions": "minecraft:awkward"}}


def recipe(input_: dict, reagent: str, output_: dict) -> dict:
    return {
        "type": "minecraft:brewing",
        "input": input_,
        "reagent": {"item": reagent},
        "output": output_,
    }


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    for old in OUT_DIR.glob("*.json"):
        old.unlink()
    files: dict[str, dict] = {}

    # 1) awkward + special ingredient -> base potion (the vanilla nether wart step is unchanged)
    for kind, spec in KINDS.items():
        if "ingredient" in spec:
            files[f"potion_{kind}_base"] = recipe(awkward_input(), spec["ingredient"], output(kind, "base", "potion"))

    # 2) redstone extends, glowstone strengthens (scales only)
    for kind, spec in KINDS.items():
        if spec.get("long"):
            files[f"potion_{kind}_long"] = recipe(
                input_stack(kind, "base", "potion"), "minecraft:redstone", output(kind, "long", "potion"))
        if spec.get("strong"):
            files[f"potion_{kind}_strong"] = recipe(
                input_stack(kind, "base", "potion"), "minecraft:glowstone_dust", output(kind, "strong", "potion"))

    # 3) gunpowder -> splash, dragon breath -> lingering, for every version
    for kind in KINDS:
        for version in versions(kind):
            files[f"potion_{kind}_{version}_splash"] = recipe(
                input_stack(kind, version, "potion"), "minecraft:gunpowder", output(kind, version, "splash"))
            files[f"potion_{kind}_{version}_lingering"] = recipe(
                input_stack(kind, version, "splash"), "minecraft:dragon_breath", output(kind, version, "lingering"))

    # 4) fermented spider eye conversions (same version tier, any form)
    conversions = [("danger", "peace"), ("glow", "mark"), ("mark", "glow")]
    for source, target in conversions:
        for version in versions(source):
            if version not in versions(target):
                continue
            for form in ("potion", "splash", "lingering"):
                suffix = "" if form == "potion" else "_" + form
                files[f"potion_{source}_to_{target}_{version}{suffix}"] = recipe(
                    input_stack(source, version, form), "minecraft:fermented_spider_eye", output(target, version, form))

    for name, data in sorted(files.items()):
        path = OUT_DIR / f"{name}.json"
        path.write_text(json.dumps(data, ensure_ascii=False, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    print(f"wrote {len(files)} recipes to {OUT_DIR}")


if __name__ == "__main__":
    main()
