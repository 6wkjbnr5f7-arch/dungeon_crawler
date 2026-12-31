#!/usr/bin/env python3
"""
Erzeugt das Bedrock-Pack unter ../bedrockpack/ (für Spieler, die über Geyser verbunden sind) und die
Zuordnungstabellen, die das Plugin dazu braucht:

  src/main/resources/bedrock/models.txt   alle Item-Modelle dungeon:<id> aus dem Java-Pack
  src/main/resources/bedrock/blocks.csv   Material -> Nummer im Pack und Ausmaße des Blocks

Aufruf (nach build_pack.py):
  python3 tools/build_bedrock_pack.py [--samples <Mojang/bedrock-samples>/resource_pack]

Mit --samples wird geprüft, dass jede verwendete Vanilla-Textur wirklich existiert. Das Pack selbst enthält
keine Texturen von Mojang: Die Block-Modelle verweisen auf Texturen, die jeder Bedrock-Client schon hat.

WICHTIG: Namen und Reihenfolge der Entity-Eigenschaften müssen zu de.dungeoncrawler.bedrock.GeyserHook passen,
die Zeichen-Codes (U+E400 ...) zu de.dungeoncrawler.hud.Glyphs.
"""
import json
import os
import re
import shutil
import sys
import uuid

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build_pack as jp  # noqa: E402

BASE = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
ROOT = os.path.join(BASE, "bedrockpack")
JAVA_PACK = os.path.join(BASE, "resourcepack", "assets", "dungeon")
RESOURCES = os.path.join(BASE, "src", "main", "resources", "bedrock")
SOURCES = os.path.join(BASE, "src", "main", "java", "de", "dungeoncrawler")
NS = "dungeoncrawler"

OPAQUE, CUTOUT, BLEND = 0, 1, 2
FULL = (0, 0, 0, 16, 16, 16)

# Bilder mit mehreren Einzelbildern untereinander: Höhe in Einzelbildern (es wird das erste gezeigt)
FRAMES = {"magma": 3, "sea_lantern": 5, "prismarine_rough": 4, "campfire_log_lit": 4}


def block(side, end=None, kind=OPAQUE, box=FULL):
    return side, end or side, kind, box


def colored(java, bedrock, kind=OPAQUE):
    names = {"light_gray": "silver"}
    return {f"{c.upper()}_{java}": block(bedrock + names.get(c, c), kind=kind) for c in (
        "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan",
        "purple", "blue", "brown", "green", "red", "black")}


# Material -> Texturen (textures/blocks/...). Ausmaße in 1/16 Block, wenn der Block kein voller Würfel ist.
BLOCKS = {
    # Unbekannte Materialien bekommen Nummer 0
    "STONE": block("stone"),
    # Farbige Blöcke
    **colored("WOOL", "wool_colored_"),
    **colored("CONCRETE", "concrete_"),
    **colored("TERRACOTTA", "hardened_clay_stained_"),
    **colored("STAINED_GLASS", "glass_", BLEND),
    "LIGHT_GRAY_CARPET": block("wool_colored_silver", box=(0, 0, 0, 16, 1, 16)),
    # Metall und Mineralien
    "IRON_BLOCK": block("iron_block"),
    "GOLD_BLOCK": block("gold_block"),
    "RAW_GOLD_BLOCK": block("raw_gold_block"),
    "COPPER_BLOCK": block("copper_block"),
    "CUT_COPPER": block("cut_copper"),
    "CHISELED_COPPER": block("chiseled_copper"),
    "WAXED_COPPER_GRATE": block("copper_grate", kind=CUTOUT),
    "WEATHERED_COPPER": block("weathered_copper"),
    "WEATHERED_CUT_COPPER": block("weathered_cut_copper"),
    "WEATHERED_CHISELED_COPPER": block("weathered_chiseled_copper"),
    "OXIDIZED_COPPER": block("oxidized_copper"),
    "OXIDIZED_CUT_COPPER": block("oxidized_cut_copper"),
    "OXIDIZED_CHISELED_COPPER": block("oxidized_chiseled_copper"),
    "COAL_BLOCK": block("coal_block"),
    "LAPIS_BLOCK": block("lapis_block"),
    "EMERALD_BLOCK": block("emerald_block"),
    "AMETHYST_BLOCK": block("amethyst_block"),
    "BUDDING_AMETHYST": block("budding_amethyst"),
    "ANVIL": block("anvil_base", "anvil_top_damaged_0", box=(2, 0, 0, 14, 16, 16)),
    "IRON_CHAIN": block("anvil_base", box=(6.5, 0, 6.5, 9.5, 16, 9.5)),
    "IRON_BARS": block("iron_bars", kind=CUTOUT, box=(0, 0, 7, 16, 16, 9)),
    "LIGHTNING_ROD": block("copper_block", box=(7, 0, 7, 9, 16, 9)),
    # Stein
    "CALCITE": block("calcite"),
    "BLACKSTONE": block("blackstone", "blackstone_top"),
    "BLACKSTONE_WALL": block("blackstone", "blackstone_top", box=(4, 0, 4, 12, 16, 12)),
    "GILDED_BLACKSTONE": block("gilded_blackstone"),
    "POLISHED_BLACKSTONE": block("polished_blackstone"),
    "POLISHED_BLACKSTONE_BRICKS": block("polished_blackstone_bricks"),
    "BASALT": block("basalt_side", "basalt_top"),
    "POLISHED_BASALT": block("polished_basalt_side", "polished_basalt_top"),
    "DEEPSLATE_TILES": block("deepslate/deepslate_tiles"),
    "SMOOTH_QUARTZ": block("quartz_block_bottom"),
    "QUARTZ_BRICKS": block("quartz_bricks"),
    "SANDSTONE": block("sandstone_normal", "sandstone_top"),
    "CUT_SANDSTONE": block("sandstone_smooth", "sandstone_top"),
    "SMOOTH_SANDSTONE": block("sandstone_top"),
    "CHISELED_SANDSTONE": block("sandstone_carved", "sandstone_top"),
    "CUT_RED_SANDSTONE": block("red_sandstone_smooth", "red_sandstone_top"),
    "PRISMARINE": block("prismarine_rough"),
    "PRISMARINE_WALL": block("prismarine_rough", box=(4, 0, 4, 12, 16, 12)),
    "PRISMARINE_BRICKS": block("prismarine_bricks"),
    "DARK_PRISMARINE": block("prismarine_dark"),
    "POINTED_DRIPSTONE": block("dripstone_block", box=(5, 0, 5, 11, 16, 11)),
    # Erde, Sand, Eis
    "COARSE_DIRT": block("coarse_dirt"),
    "MUD": block("mud"),
    "SAND": block("sand"),
    "SNOW_BLOCK": block("snow"),
    "ICE": block("ice", kind=BLEND),
    "PACKED_ICE": block("ice_packed"),
    "BLUE_ICE": block("blue_ice"),
    "MAGMA_BLOCK": block("magma"),
    # Holz und Pflanzen
    "OAK_LOG": block("log_oak", "log_oak_top"),
    "DARK_OAK_LOG": block("log_big_oak", "log_big_oak_top"),
    "STRIPPED_SPRUCE_LOG": block("stripped_spruce_log", "stripped_spruce_log_top"),
    "SPRUCE_PLANKS": block("planks_spruce"),
    "BIRCH_PLANKS": block("planks_birch"),
    "DARK_OAK_PLANKS": block("planks_big_oak"),
    "OAK_LEAVES": block("leaves_oak_carried", kind=CUTOUT),
    "AZALEA_LEAVES": block("azalea_leaves", kind=CUTOUT),
    "FLOWERING_AZALEA_LEAVES": block("azalea_leaves_flowers", kind=CUTOUT),
    "MANGROVE_ROOTS": block("mangrove_roots_side", "mangrove_roots_top", CUTOUT),
    "MOSS_BLOCK": block("moss_block"),
    "MOSS_CARPET": block("moss_block", box=(0, 0, 0, 16, 1, 16)),
    "BROWN_MUSHROOM_BLOCK": block("mushroom_block_skin_brown"),
    "RED_MUSHROOM_BLOCK": block("mushroom_block_skin_red"),
    "WARPED_WART_BLOCK": block("warped_wart_block"),
    "TUBE_CORAL_BLOCK": block("coral_blue"),
    "BRAIN_CORAL_BLOCK": block("coral_pink"),
    "FIRE_CORAL_BLOCK": block("coral_red"),
    "COBWEB": block("web", kind=CUTOUT),
    # Licht
    "SEA_LANTERN": block("sea_lantern"),
    "SHROOMLIGHT": block("shroomlight"),
    "GLOWSTONE": block("glowstone"),
    "PEARLESCENT_FROGLIGHT": block("pearlescent_froglight_side", "pearlescent_froglight_top"),
    "REDSTONE_LAMP": block("redstone_lamp_off"),
    "BEACON": block("beacon"),
    "LANTERN": block("shroomlight", "anvil_base", box=(5, 0, 5, 11, 7, 11)),
    "SOUL_LANTERN": block("sea_lantern", "anvil_base", box=(5, 0, 5, 11, 7, 11)),
    "END_ROD": block("quartz_block_bottom", box=(7, 0, 7, 9, 16, 9)),
    "CAMPFIRE": block("campfire_log_lit", box=(0, 0, 0, 16, 7, 16)),
    # Sonstiges
    "GLASS": block("glass", kind=CUTOUT),
    "NOTE_BLOCK": block("noteblock"),
    "TNT": block("tnt_side", "tnt_top"),
}

# Materialien im Gegner-, Artefakt- und Geschenk-Code, die nie als Block-Display erscheinen
NOT_BLOCKS = {"AIR", "BOW", "STICK", "IRON_SHOVEL", "IRON_AXE", "AMETHYST_SHARD",
              "LEATHER_HELMET", "LEATHER_CHESTPLATE", "LEATHER_LEGGINGS", "LEATHER_BOOTS",
              "GRAVEL", "WATER", "LIGHT", "BARRIER"}


# ---------------------------------------------------------------- Hilfen
def path(*parts):
    p = os.path.join(ROOT, *parts)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    return p


def write_json(obj, *parts):
    with open(path(*parts), "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")


def prop(name):
    return f"q.property('{NS}:{name}')"


# ---------------------------------------------------------------- Manifest
def build_manifest():
    # Die Version setzt das Plugin beim Start (BedrockPack), damit der Client ein geändertes Pack neu lädt.
    uid = lambda n: str(uuid.uuid5(uuid.NAMESPACE_URL, "dungeoncrawler/bedrock/" + n))
    write_json({
        "format_version": 2,
        "header": {"name": "Dungeon Crawler", "description": "Bosse, Items und Symbole des Dungeons",
                   "uuid": uid("header"), "version": [0, 0, 0], "min_engine_version": [1, 21, 70]},
        "modules": [{"type": "resources", "uuid": uid("module"), "version": [0, 0, 0]}],
    }, "manifest.json")
    shutil.copy(os.path.join(BASE, "resourcepack", "pack.png"), path("pack_icon.png"))


# ---------------------------------------------------------------- Items
def menu_icon():
    """Beutel für das Ausrüstungs-Item (auf Java das Vanilla-Bündel)."""
    return jp.sprite([
        "....RRRR....",
        "...R....R...",
        "...TTTTTT...",
        "..BBBBBBBB..",
        ".BLBBBBBBBD.",
        ".BLBBGGBBBD.",
        ".BLBBGGBBBD.",
        ".BLBBBBBBBD.",
        ".BBBBBBBBDD.",
        "..DDDDDDDD..",
    ], {"R": jp.hexc("#d9a93a"), "T": jp.hexc("#5a3a20"), "B": jp.hexc("#a8703a"), "L": jp.hexc("#d49a5a"),
        "D": jp.hexc("#7a4e28"), "G": jp.hexc("#f2c84b")}, dx=2, dy=3)


def build_items():
    ids = sorted(f[:-5] for f in os.listdir(os.path.join(JAVA_PACK, "items")))
    data = {}
    for iid in ids:
        shutil.copy(os.path.join(JAVA_PACK, "textures", "item", iid + ".png"), path("textures", "items", "dungeon", iid + ".png"))
        data[f"{NS}.{iid}"] = {"textures": f"textures/items/dungeon/{iid}"}
    menu_icon().save(path("textures", "items", "dungeon", "menue.png"))
    data[f"{NS}.menue"] = {"textures": "textures/items/dungeon/menue"}
    write_json({"resource_pack_name": NS, "texture_name": "atlas.items", "texture_data": data}, "textures", "item_texture.json")
    os.makedirs(RESOURCES, exist_ok=True)
    with open(os.path.join(RESOURCES, "models.txt"), "w", encoding="utf-8") as f:
        f.write("\n".join(ids) + "\n")
    return ids


def build_armor():
    """Getragene Rüstung: dieselben Bilder wie im Java-Pack, als Attachable je Teil."""
    parts = {"": ("chestplate", "chest", 1), "_helm": ("helmet", "helmet", 1),
             "_beinschutz": ("leggings", "leg", 2), "_stiefel": ("boots", "boot", 1)}
    for aid in jp.ARMORS:
        for layer, folder in ((1, "humanoid"), (2, "humanoid_leggings")):
            shutil.copy(os.path.join(JAVA_PACK, "textures", "entity", "equipment", folder, aid + ".png"),
                        path("textures", "models", "armor", "dungeon", f"{aid}_{layer}.png"))
        for suffix, (geo, visible, layer) in parts.items():
            item = f"{NS}:{aid}{suffix}"

            def desc(identifier, geometry, extra=None, scripts=None):
                return {"format_version": "1.10.0", "minecraft:attachable": {"description": {
                    "identifier": identifier,
                    **(extra or {}),
                    "materials": {"default": "armor", "enchanted": "armor_enchanted"},
                    "textures": {"default": f"textures/models/armor/dungeon/{aid}_{layer}",
                                 "enchanted": "textures/misc/enchanted_actor_glint"},
                    "geometry": {"default": geometry},
                    "scripts": {"parent_setup": f"variable.{visible}_layer_visible = 0.0;", **(scripts or {})},
                    "render_controllers": ["controller.render.armor"]}}}
            write_json(desc(item, f"geometry.humanoid.armor.{geo}"), "attachables", f"{aid}{suffix}.json")
            write_json(desc(item + ".player", f"geometry.player.armor.{geo}",
                            {"item": {item: "query.owner_identifier == 'minecraft:player'"}}),
                       "attachables", f"{aid}{suffix}.player.json")


# ---------------------------------------------------------------- Symbole im HUD
def build_glyphs():
    """Schriftseite E4: Lebenskugel in 21 Stufen (U+E400 ...), Kristall (U+E420), Stern (U+E421)."""
    cell = 16
    sheet = Image.new("RGBA", (cell * 16, cell * 16), (0, 0, 0, 0))

    def put(code, img):
        i = code & 0xFF
        sheet.paste(img, ((i % 16) * cell + (cell - img.width) // 2, (i // 16) * cell + (cell - img.height) // 2))
    for i in range(jp.ORB_STAGES):
        put(0xE400 + i, small_orb(i / (jp.ORB_STAGES - 1)))
    put(0xE420, jp.crystal())
    put(0xE421, jp.star_icon().resize((14, 14), Image.NEAREST))
    sheet.save(path("font", "glyph_E4.png"))


def small_orb(fill):
    """Die Lebenskugel mit 16 Pixeln Durchmesser (eigene Zeichnung, verkleinert wäre sie unscharf)."""
    img = jp.new(16, 16)
    level = 13.5 - fill * 12
    for y in range(16):
        for x in range(16):
            r = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if r > 7.9:
                continue
            if r > 6.3:
                c = jp.shade(jp.hexc("#b88a3c"), 1.2 - (x + y) / 40)
            elif y >= level:
                c = jp.shade(jp.hexc("#e0283c"), 1.15 - (y - level) / 24)
            else:
                c = jp.hexc("#1d1016")
            if (x, y) in ((5, 4), (4, 5), (5, 5), (6, 4)):
                c = tuple(min(255, v + 70) for v in c[:3]) + (c[3],)
            jp.px(img, x, y, c)
    return img


# ---------------------------------------------------------------- Block-Modelle
def build_blocks():
    textures = {}

    def tex(name):
        return "Texture." + textures.setdefault(name, "t%d" % len(textures))
    side_tex, end_tex, side_geo, end_geo, materials = [], [], [], [], []
    kinds = ["Material.opaque", "Material.cutout", "Material.blend"]
    rows = []
    for i, (name, (side, end, kind, box)) in enumerate(BLOCKS.items()):
        side_tex.append(tex(side))
        end_tex.append(tex(end))
        side_geo.append("Geometry.side%d" % FRAMES.get(side, 1))
        end_geo.append("Geometry.end%d" % FRAMES.get(end, 1))
        materials.append(kinds[kind])
        rows.append(",".join([name, str(i)] + [format(v / 16, "g") for v in box]))
    os.makedirs(RESOURCES, exist_ok=True)
    with open(os.path.join(RESOURCES, "blocks.csv"), "w", encoding="utf-8") as f:
        f.write("# erzeugt von tools/build_bedrock_pack.py: Material,Nummer,x1,y1,z1,x2,y2,z2\n" + "\n".join(rows) + "\n")

    # Würfel um den Ursprung; Seiten und Deckel getrennt, weil sie verschiedene Texturen haben können
    geometries = []
    frames = sorted({1, *FRAMES.values()})
    for part, faces in (("side", ("north", "east", "south", "west")), ("end", ("up", "down"))):
        for n in frames:
            geometries.append({
                "description": {"identifier": f"geometry.{NS}.{part}{n}", "texture_width": 16, "texture_height": 16 * n,
                                "visible_bounds_width": 48, "visible_bounds_height": 48, "visible_bounds_offset": [0, 0, 0]},
                "bones": [{"name": "turn", "pivot": [0, 0, 0]},
                          {"name": "block", "parent": "turn", "pivot": [0, 0, 0], "cubes": [
                              {"origin": [-8, -8, -8], "size": [16, 16, 16],
                               "uv": {f: {"uv": [0, 0], "uv_size": [16, 16]} for f in faces}}]}]})
    write_json({"format_version": "1.12.0", "minecraft:geometry": geometries}, "models", "entity", "dungeon_block.geo.json")

    controllers, listed = {}, []
    for part, tex_list, geo_list in (("side", side_tex, side_geo), ("end", end_tex, end_geo)):
        for glow in (False, True):
            name = f"controller.render.{NS}.{part}" + ("_glow" if glow else "")
            index = prop("block")
            controllers[name] = {
                "arrays": {"textures": {"Array.textures": tex_list}, "geometries": {"Array.geometries": geo_list},
                           "materials": {"Array.materials": materials}},
                "geometry": f"Array.geometries[{index}]",
                "materials": [{"*": f"Array.materials[{index}]"}],
                "textures": [f"Array.textures[{index}]"],
                **({"ignore_lighting": True} if glow else {})}
            listed.append({name: prop("glow") if glow else "!" + prop("glow")})
    write_json({"format_version": "1.10.0", "render_controllers": controllers},
               "render_controllers", "dungeon_block.render_controllers.json")

    # Verschiebung, Größe und Drehung gleiten in der vom Server genannten Zeit zum neuen Wert,
    # sobald sich die laufende Nummer "seq" ändert (wie die Interpolation der Block-Displays auf Java).
    values = ["tx", "ty", "tz", "sx", "sy", "sz", "rx", "ry", "rz"]
    # Beim ersten Bild gibt es noch keinen Ausgangswert: direkt am Ziel anfangen
    start = " ".join(f"v.f{n} = v.seq < 0 ? {prop(n)} : v.c{n};" for n in values)
    pre = [f"({prop('seq')} != v.seq) ? {{ {start} v.t0 = q.life_time; v.seq = {prop('seq')}; }};",
           f"v.p = {prop('time')} <= 0 ? 1 : math.clamp((q.life_time - v.t0) / {prop('time')}, 0, 1);"]
    pre += [f"v.c{n} = math.{'lerprotate' if n[0] == 'r' else 'lerp'}(v.f{n}, {prop(n)}, v.p);" for n in values]
    pre += [f"v.yaw = v.first ? {prop('yaw')} : math.lerprotate(v.yaw, {prop('yaw')}, math.clamp(q.delta_time * 14, 0, 1));",
            "v.first = 0;"]
    write_json({"format_version": "1.10.0", "minecraft:client_entity": {"description": {
        "identifier": f"{NS}:block",
        "materials": {"opaque": "entity", "cutout": "entity_alphatest", "blend": "entity_alphablend"},
        "textures": {key: "textures/blocks/" + name for name, key in textures.items()},
        "geometry": {f"{p}{n}": f"geometry.{NS}.{p}{n}" for p in ("side", "end") for n in frames},
        "animations": {"pose": f"animation.{NS}.block"},
        "scripts": {"initialize": ["v.seq = -1;", "v.t0 = 0;", "v.p = 1;", "v.yaw = 0;", "v.first = 1;"]
                                  + [f"v.c{n} = 0; v.f{n} = 0;" for n in values],
                    "pre_animation": pre, "animate": ["pose"]},
        "render_controllers": listed}}}, "entity", "dungeon_block.entity.json")
    write_json({"format_version": "1.8.0", "animations": {f"animation.{NS}.block": {
        "loop": True, "bones": {
            "turn": {"rotation": [0, "v.yaw", 0]},
            "block": {"position": ["v.ctx * 16", "v.cty * 16", "v.ctz * -16"],
                      "rotation": ["v.crx", "v.cry", "v.crz"],
                      "scale": ["v.csx", "v.csy", "v.csz"]}}}}}, "animations", "dungeon_block.animation.json")
    return textures


# ---------------------------------------------------------------- Prüfungen
def check_materials():
    """Jedes Material im Gegner-, Artefakt- und Geschenk-Code muss eine Textur haben."""
    used = set()
    for folder in ("boss", "ability", "gift", "mission/mechanic"):
        for d, _, files in os.walk(os.path.join(SOURCES, folder)):
            for f in files:
                with open(os.path.join(d, f), encoding="utf-8") as src:
                    used |= set(re.findall(r"\bMaterial\.([A-Z][A-Z0-9_]+)\b", src.read()))
    missing = sorted(used - set(BLOCKS) - NOT_BLOCKS)
    if missing:
        sys.exit("Ohne Bedrock-Textur (in BLOCKS ergänzen): " + ", ".join(missing))


def check_textures(textures, samples):
    for name in textures:
        files = [os.path.join(samples, "textures", "blocks", name + e) for e in (".png", ".tga")]
        found = [f for f in files if os.path.exists(f)]
        if not found:
            sys.exit(f"Textur fehlt in den Vanilla-Dateien: textures/blocks/{name}")
        w, h = Image.open(found[0]).size
        if h // w != FRAMES.get(name, 1):
            sys.exit(f"textures/blocks/{name}: {h // w} Einzelbilder, in FRAMES steht {FRAMES.get(name, 1)}")
    print(f"{len(textures)} Vanilla-Texturen geprüft.")


def main():
    check_materials()
    if os.path.isdir(ROOT):
        shutil.rmtree(ROOT)
    os.makedirs(ROOT)
    build_manifest()
    ids = build_items()
    build_armor()
    build_glyphs()
    textures = build_blocks()
    if "--samples" in sys.argv:
        check_textures(textures, sys.argv[sys.argv.index("--samples") + 1])
    print(f"Bedrock-Pack erzeugt: {ROOT}  ({len(ids)} Items, {len(BLOCKS)} Blöcke)")


if __name__ == "__main__":
    main()
