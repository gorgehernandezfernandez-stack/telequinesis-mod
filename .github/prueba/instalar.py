#!/usr/bin/env python3
"""Instala Minecraft 1.20.1 con Forge como lo hace un launcher y escribe el comando para abrirlo.

Uso: instalar.py CARPETA   ->   deja CARPETA/abrir.sh
"""
import concurrent.futures
import json
import shlex
import shutil
import subprocess
import sys
import urllib.request
from pathlib import Path

MC = "1.20.1"
root = Path(sys.argv[1]).resolve()
libs = root / "libraries"


def get(url, to=None):
    for turn in range(4):
        try:
            with urllib.request.urlopen(url, timeout=60) as r:
                data = r.read()
            break
        except OSError:
            if turn == 3:
                raise
    if to is None:
        return data
    to.parent.mkdir(parents=True, exist_ok=True)
    to.write_bytes(data)


def allowed(rules):
    ok = not rules
    for r in rules or []:
        fits = "features" not in r and r.get("os", {}).get("name", "linux") == "linux" and r.get("os", {}).get("arch", "x64") != "x86"
        if fits:
            ok = r["action"] == "allow"
    return ok


def flat(args):
    out = []
    for a in args:
        if isinstance(a, str):
            out.append(a)
        elif allowed(a.get("rules")):
            out += a["value"] if isinstance(a["value"], list) else [a["value"]]
    return out


promos = json.loads(get("https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json"))["promos"]
forge = promos.get(MC + "-recommended") or promos[MC + "-latest"]
print("Forge", forge)
root.mkdir(parents=True, exist_ok=True)
(root / "launcher_profiles.json").write_text('{"profiles":{}}')
installer = root / "installer.jar"
get(f"https://maven.minecraftforge.net/net/minecraftforge/forge/{MC}-{forge}/forge-{MC}-{forge}-installer.jar", installer)
subprocess.run(["java", "-jar", str(installer), "--installClient", str(root)], check=True, cwd=root, stdout=subprocess.DEVNULL)

name = f"{MC}-forge-{forge}"
child = json.loads((root / "versions" / name / (name + ".json")).read_text())
parent = json.loads((root / "versions" / MC / (MC + ".json")).read_text())
jar = root / "versions" / name / (name + ".jar")
if not jar.exists():
    shutil.copy(root / "versions" / MC / (MC + ".jar"), jar)

# bibliotecas: primero las de Forge
classpath, seen, todo = [], set(), []
for lib in child["libraries"] + parent["libraries"]:
    if not allowed(lib.get("rules")):
        continue
    part = lib["name"].split("@")[0].split(":")
    key = (part[0], part[1], part[3] if len(part) > 3 else "")
    if key in seen:
        continue
    seen.add(key)
    art = lib["downloads"]["artifact"]
    path = libs / art["path"]
    if not path.exists() and art.get("url"):
        todo.append((art["url"], path))
    classpath.append(str(path))
classpath.append(str(jar))

# recursos, menos la música
index = parent["assetIndex"]
assets = root / "assets"
get(index["url"], assets / "indexes" / (index["id"] + ".json"))
for path, o in json.loads((assets / "indexes" / (index["id"] + ".json")).read_text())["objects"].items():
    if path.startswith(("minecraft/sounds/music/", "minecraft/sounds/records/")):
        continue
    h = o["hash"]
    todo.append((f"https://resources.download.minecraft.net/{h[:2]}/{h}", assets / "objects" / h[:2] / h))
with concurrent.futures.ThreadPoolExecutor(32) as pool:
    list(pool.map(lambda t: get(*t), todo))
print(len(classpath), "bibliotecas,", len(todo), "descargas")

natives = root / "natives"
natives.mkdir(exist_ok=True)
values = {
    "natives_directory": natives, "launcher_name": "prueba", "launcher_version": "1", "classpath": ":".join(classpath),
    "classpath_separator": ":", "library_directory": libs, "version_name": name, "game_directory": root,
    "assets_root": assets, "assets_index_name": index["id"], "auth_player_name": "Prueba", "auth_uuid": "0" * 32,
    "auth_access_token": "0", "clientid": "0", "auth_xuid": "0", "user_type": "legacy", "version_type": "release",
}


def fill(a):
    for k, v in values.items():
        a = a.replace("${" + k + "}", str(v))
    return a


cmd = ["java", "-Xmx3G"]
cmd += [fill(a) for a in flat(parent["arguments"]["jvm"]) + flat(child["arguments"].get("jvm", []))]
cmd += [child["mainClass"]]
cmd += [fill(a) for a in flat(parent["arguments"]["game"]) + flat(child["arguments"].get("game", []))]
cmd += ["--width", "854", "--height", "480"]
(root / "abrir.sh").write_text("cd " + shlex.quote(str(root)) + "\nexec " + " ".join(shlex.quote(c) for c in cmd) + "\n")
