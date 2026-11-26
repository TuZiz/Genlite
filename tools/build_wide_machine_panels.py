"""Build the in-game wide machine panel assets and paired YAML placements."""
import argparse
from collections import defaultdict
from zipfile import ZipFile
from importlib.util import module_from_spec, spec_from_file_location
from pathlib import Path
import json
import re
import sys

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "target/compat-tools/pythondeps"))
import yaml

ART = ROOT / "art/gui/press-style-machines/native-v5/build_preview.py"
spec = spec_from_file_location("wide_preview", ART)
native = module_from_spec(spec)
spec.loader.exec_module(native)
PACK = ROOT / "craftengine/genlite"
TEX = PACK / "resourcepack/assets/genlite/textures/font"
WIDE = TEX / "machine_wide"
CE = PACK / "configuration/界面/机器宽面板.yml"
SOURCE = ROOT / "src/main/resources/gui"
WIDE.mkdir(exist_ok=True)
CE.parent.mkdir(parents=True, exist_ok=True)
BASE = 0x106400
ROW_STRIDE = 0x100
BACKGROUND = 0x106300
EYE = 0x106304
PROGRESS = 0x106306
TOPS = (4, 37, 58, 76)
SHAPE = ("FFFF OOOO", "FFFF OOOO", "SSSSSSSSS", "UUUPPP  H")
FONT = native.base.FONT


class Quoted(yaml.SafeDumper):
    def ignore_aliases(self, data):
        return True


Quoted.add_representer(str, lambda dumper, value: dumper.represent_scalar("tag:yaml.org,2002:str", value, style="'"))


def dump(data):
    return yaml.dump(data, Dumper=Quoted, allow_unicode=True, sort_keys=False, default_flow_style=False, width=10000)


def placement(text, x, row, width, color, center=False, alert=None):
    result = dict(text=text, x=x, row=row, width=width, color=color, **{"alert-color": alert or color})
    if center:
        result["align"] = "center"
    return result


def prepare():
    panels = {}
    for name in ("generator", "core"):
        is_core = name == "core"
        path = SOURCE / (name + ".yml")
        text = path.read_text(encoding="utf-8")
        data = yaml.safe_load(text)
        original = data["pixel"].get("labels", {})
        labels = json.loads(json.dumps(original, ensure_ascii=False))
        if is_core:
            labels["control"]["enabled"] = "停止供能"
            labels["control"]["disabled"] = "开启供能"

        lines = {
            "name": placement("<panel_name>", 13, 0, 59, "#352C25"),
            "level": placement("<level>级", 75, 0, 25, "#352C25", True),
            "state": placement("<panel_status>", 124, 0, 44, "#FAEED7", True),
            "fuel-count": placement("<panel_fuel>", 31, 1, 45, "#615449"),
        }
        if is_core:
            lines["bound"] = placement("已绑定 <bound_count> 台", 9, 2, 158, "#615449", True)
        else:
            lines["output-mode"] = placement("<panel_mode>", 105, 1, 44, "#84532E")
            lines["batch"] = placement("<output_item>×<count> / <seconds>秒", 13, 2, 90, "#352C25")
        lines["upgrade"] = placement("升级", 8, 3, 50, "#352C25", True)
        lines["control"] = placement("<panel_control>", 63, 3, 50, "#FFF0D7", True)
        panels[name] = dict(path=path, raw=text, old=data, lines=lines, labels=labels)
    return panels


def bitmap_atlas(panels, images):
    original = json.loads((ROOT / "tools/machine-panel-characters.json").read_text(encoding="utf8"))
    def phrases(node):
        for value in node.values():
            if isinstance(value, dict):
                yield from phrases(value)
            else:
                yield value
    required = ''.join(phrase for panel in panels.values() for phrase in phrases(panel["labels"]))
    required += ''.join(re.sub(r"<[^>]+>", "", row["text"]) for panel in panels.values() for row in panel["lines"].values())
    required += "0123456789.?级秒能量可产个千万亿原石橡木原木铁锭缺少燃料"
    characters = original + sorted({c for c in required if c.isalnum() and c not in original})
    if len(characters)>ROW_STRIDE:
        raise ValueError("Wide panel alphabet exceeds its 256-glyph row allocation")
    widths = []
    for index, character in enumerate(characters):
        if index < len(original):
            path = "machine/char_" + str(index) + ".png"
            with Image.open(TEX / path) as asset:
                width = asset.width
        else:
            box = FONT.getbbox(character)
            mask = Image.new("1", (box[2] - box[0], 10))
            ImageDraw.Draw(mask).text((-box[0], -native.base.TEXT_TOP), character, font=FONT, fill=1)
            width = mask.getbbox()[2]
            mask = mask.crop((0, 0, width, 10))
            asset = Image.new("RGBA", mask.size)
            asset.paste("#FFFFFF", (0, 0, *mask.size), mask)
            path = "machine_wide/char_" + str(index) + ".png"
            asset.save(TEX / path)
        widths.append(width)
        for row, top in enumerate(TOPS):
            images[f"genlite:machine_wide_char_{row}_{index}"] = provider(
                chr(BASE + row * ROW_STRIDE + index), path, 10, top)
    return characters, widths


def provider(character, path, height, top):
    return dict(height=height, ascent=13-top, font="minecraft:default", file=f"genlite:font/{path}", char=character)


def render_background(core, alert):
    icons = {
        "fuel": native.base.load_icon(PACK / "resourcepack/assets/genlite/textures/item/fuel.png"),
        "chest": native.base.load_icon(ROOT / "art/gui/console-preview-v1/chest-reference.png"),
    }
    image = native.machine(core, icons).crop((0, 0, 176, 90))
    draw = ImageDraw.Draw(image)
    draw.rectangle((12, 3, 72, 14), fill="#C9BDA9")
    draw.rectangle((75, 4, 99, 14), fill="#B4A58C")
    draw.rectangle((117, 4, 168, 14), fill="#713C35" if alert else "#3E513C")
    draw.rectangle((121, 8, 122, 9), fill="#E5997C" if alert else "#B9D58A")
    draw.rectangle((31, 36, 76, 48), fill="#DFCDB3")
    if not core:
        draw.rectangle((104, 36, 147, 48), fill="#DFCDB3")
    draw.rectangle((9, 58, 166, 67), fill="#DFD3BE")
    native.previous.key(image, (7, 58), "")
    native.previous.key(image, (62, 113), "", True)
    draw.rectangle((150, 73, 170, 88), fill="#C9BDA9")
    return image


def patch_menu(panel, name, alphabet, widths):
    path, text, data = panel["path"], panel["raw"], panel["old"]
    core = name == "core"
    previous = data["pixel"]
    index = int(core)
    pixel = {
        **previous,
        "background": chr(BACKGROUND + index),
        "alert-background": chr(BACKGROUND + 2 + index),
        "base": BASE, "stride": ROW_STRIDE, "characters": "".join(alphabet), "widths": widths,
        "labels": panel["labels"], "lines": panel["lines"],
        "fuel-summary": {"core":"<amount>能量","exact":"可产<amount>个","compact":"可产<amount>"},
        "eye": {"x":152, "advance":18, "shown":chr(EYE), "hidden":chr(EYE+1)},
    }
    if not core:
        pixel["progress"] = {"x":105,"advance":59,"frames":[chr(PROGRESS+i) for i in range(11)]}
    text = re.split(r"(?m)^'?pixel'?:\s*$", text, maxsplit=1)[0]
    text = re.sub(r"(?m)^shape:\s*\n(?:  - [^\n]+\n)+", "shape:\n"+''.join(f"  - '{row}'\n" for row in SHAPE), text, count=1)
    text = re.sub(r"(?m)^machine-panel-version: \d+", "machine-panel-version: 10", text, count=1)
    path.write_text(text.rstrip()+"\n\n"+dump({"pixel":pixel}),encoding="utf8",newline="\n")
    assert yaml.safe_load(path.read_text(encoding="utf8"))["shape"] == list(SHAPE)
    for alert in (False, True):
        suffix = "_alert" if alert else ""
        filename = name + suffix
        render_background(core, alert).save(WIDE / (filename + ".png"))
        yield "genlite:machine_wide_" + filename, provider(
            chr(BACKGROUND+index+(2 if alert else 0)), f"machine_wide/{filename}.png",90,0)


def main():
    images = {}
    panels = prepare()
    alphabet, widths = bitmap_atlas(panels, images)
    for name, panel in panels.items():
        images.update(patch_menu(panel,name,alphabet,widths))
    for i in range(2):
        path = f"eye_{i}.png"
        native.previous.press.eye(bool(i)).crop((0,1,17,13)).save(WIDE/path)
        images[f"genlite:machine_wide_eye_{i}"] = provider(chr(EYE+i),"machine_wide/"+path,12,75)
    for i in range(11):
        image = Image.new("RGBA",(58,8),"#574839")
        draw = ImageDraw.Draw(image)
        draw.rectangle((0,0,57,7),outline="#7F6C56")
        for step in range(10):
            x = 3 + step * 5
            draw.rectangle((x,2,x+3,5),fill="#E7B16D" if step < i else "#847158")
        path = f"progress_{i}.png"
        image.save(WIDE/path)
        images[f"genlite:machine_wide_progress_{i}"] = provider(chr(PROGRESS+i),"machine_wide/"+path,8,59)
    CE.write_text("# 四行机器宽面板，旧版字形保留在原资源文件。\n"+dump({"schema-version":1,"images":images}),encoding="utf8")


def check_merged_pack(path):
    """Audit decoded providers, including glyphs originating in other plugins' JSON."""
    expected = {row["char"]: (row["file"], row["height"], row["ascent"])
                for row in yaml.safe_load(CE.read_bytes())["images"].values()}
    with ZipFile(path) as archive:
        for name in ("default", "uniform"):
            font = json.loads(archive.read(f"assets/minecraft/font/{name}.json"))
            occurrences = defaultdict(list)
            for provider in font["providers"]:
                if provider["type"] == "bitmap":
                    info = (provider["file"], provider["height"], provider["ascent"])
                    for row in provider["chars"]:
                        for char in row:
                            if char in expected:
                                occurrences[char].append(info)
                elif provider["type"] == "space":
                    for char in expected.keys() & provider["advances"].keys():
                        occurrences[char].append(("space", provider["advances"][char], None))
            for char, intended in expected.items():
                if occurrences[char] != [intended]:
                    raise ValueError(f"{name}: U+{ord(char):X} expected {intended}, found {occurrences[char]}")
            print(f"{name}: verified {len(expected)} wide-panel glyphs in the merged pack")


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--check-pack", type=Path, help="Verify the complete CraftEngine ZIP before leaf-split")
    options = cli.parse_args()
    if options.check_pack:
        check_merged_pack(options.check_pack)
    else:
        main()
