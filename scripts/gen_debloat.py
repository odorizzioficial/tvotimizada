"""Gera app/src/main/assets/debloat_lists.json a partir das listas do cleanyourtv (MIT).
Porta do ListParser/Grouping do TidyTV (MIT). Uso: python3 gen_debloat.py <cleanyourtv> <saida>"""
import json, os, re, sys

SRC, OUT = sys.argv[1], sys.argv[2]
PKG = re.compile(r"^[A-Za-z_][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+$")
TOKEN = re.compile(r"[A-Za-z_][A-Za-z0-9_]*(?:\.[A-Za-z0-9_]+)+")
STOCK = re.compile(r"Stock launcher:\s*([A-Za-z_][A-Za-z0-9_.]*[A-Za-z0-9_])")
KEEP_WORDS = re.compile(r"\b(keep|kept|must stay|stays? enabled|leave .* enabled|left enabled|do not disable|don't disable|needed)\b", re.I)
OWNER_CHOICE = re.compile(r"choice|optional|not used|personal|unused|comment out", re.I)
NOT_OFFERED = re.compile(r"protected|not on this|refused|cannot|can't|keep|needed|build-and-install|not installed", re.I)
NOT_FOR_US = {"tivo-stream-4k"}
REMOTE_ESSENTIALS = {"com.google.android.katniss", "com.google.android.tv.assistant",
                     "com.google.android.tv.remote.service", "com.tcl.keyhelp", "com.tcl.micmanager"}
STREAMING = ["netflix", "youtube", "amazonvideo", "primevideo", "disney", "hulu", "hotstar", "spotify",
             "twitch", "plex", "wbd.stream", "hbo", "peacock", "paramount", "tubi", "pluto", "crunchyroll",
             "dazn", "zee5", "sonyliv", "jio", "erosnow", "eros.now", "mubi", "apple.atve", "rakuten", "viki",
             "vudu", "fubo", "sling", "deezer", "tidal", "amazon.music", "google.android.videos", "tvmusic",
             "globo", "claro", "vivo", "starplus"]
GROUPS = ["ADS", "PRELOADED", "VOICE", "CASTING", "UPDATES", "STREAMING"]
ON_BY_DEFAULT = {"ADS": True, "PRELOADED": True}

def any_in(s, *n): return any(x in s for x in n)

def group_of(pkg, section, note):
    p = pkg.lower(); s = (section + " " + note).lower()
    if any_in(p, "katniss", "alexa", "assistant", "voice", "speech", "vui", "micmanager") or any_in(s, "voice", "assistant", "alexa", "microphone"):
        return "VOICE"
    if any_in(p, "mediashell", "airplay", "miracast", "dlna", "milink", "screencast", "mirror", "chromecast", ".cast") or any_in(s, "cast", "mirroring", "airplay", "miracast", "dlna"):
        return "CASTING"
    if any_in(p, ".ota", "ota.", "update", "upgrade", "fota") or any_in(s, "firmware update", "ota", "updater", "update service"):
        return "UPDATES"
    if any(x in p for x in STREAMING) or "streaming" in s:
        return "STREAMING"
    if any_in(s, "telemetry", "tracking", "analytics", "acr", " ad", "ads", "promo", "recommendation", "sponsored",
              "patchwall", "content row", "feedback", "report", "metrics", "samba", "alphonso", "demo", "shop",
              "store mode", "retail", "hotel", "data collection") or any_in(p, "analytics", "ads", "acr", "telemetry", "tracker", "report", "feedback", "demo"):
        return "ADS"
    return "PRELOADED"

def optional_entry(body):
    parts = body.split(None, 1)
    if not parts or not PKG.match(parts[0]): return None
    rest = parts[1].strip() if len(parts) > 1 else ""
    if rest and not rest.startswith("#"): return None
    return parts[0], rest.lstrip("#").strip()

def keep_packages(header):
    text = " ".join(header)
    sentences = re.split(r"(?<=[.;:])\s+(?=[A-Z(])", text)
    out = set()
    for s in sentences:
        if KEEP_WORDS.search(s):
            for m in TOKEN.findall(s):
                m = m.rstrip(".")
                if PKG.match(m) and m.count(".") >= 2: out.add(m)
    return out

def parse(list_id, raw):
    lines = raw.lstrip("\ufeff").split("\n")
    if not lines or not lines[0].lstrip().startswith("#"): return None
    header, entries, optional = [], [], []
    seen = False; section = ""; block_start = True
    for line in lines:
        line = line.rstrip("\r"); t = line.strip()
        if not t: block_start = True; continue
        if t.startswith("#"):
            body = t[1:].strip()
            if not seen: header.append(body)
            opt = optional_entry(body)
            if seen and opt: optional.append((opt[0], section, opt[1]))
            elif block_start and body:
                section = body; block_start = False
        else:
            code = line.split("#", 1)[0].strip()
            note = line.split("#", 1)[1].strip() if "#" in line else ""
            pkg = code.split()[0] if code else ""
            if re.search(r"\s", code) or not PKG.match(pkg): return None
            seen = True; block_start = False
            entries.append((pkg, section, note))
    if not entries: return None
    pk = [e[0] for e in entries]
    if len(pk) != len(set(pk)): return None
    listed = set(pk)
    seen_opt = set(); opts = []
    for o in optional:
        if o[0] in listed or o[0] in seen_opt: continue
        seen_opt.add(o[0]); opts.append(o)
    htext = "\n".join(header)
    m = STOCK.search(htext)
    return dict(id=list_id, title=header[0] if header else "", h2=header[1] if len(header) > 1 else "",
                entries=entries, optional=opts, stock=m.group(1) if m else None,
                keep=keep_packages(header), fire=("Fire OS" in htext or "fire-tv" in list_id),
                hide=("pm hide" in htext))

def short_label(pkg, note):
    n = re.split(r"[,;(]| - | -- ", note)[0].strip()
    if 3 <= len(n) <= 40 and "re-enable" not in n.lower():
        return n[0].upper() + n[1:]
    return ""

lists = []
ex = os.path.join(SRC, "examples")
for folder in sorted(os.listdir(ex)):
    d = os.path.join(ex, folder)
    if not os.path.isdir(d) or folder in NOT_FOR_US: continue
    for f in sorted(os.listdir(d)):
        if not (f.startswith("debloat") and f.endswith(".txt")): continue
        lid = folder if f == "debloat.txt" else folder + "-" + f[len("debloat-"):-4]
        r = parse(lid, open(os.path.join(d, f), encoding="utf-8", errors="replace").read())
        if r and not r["hide"]: lists.append(r)

out = []
for l in lists:
    items = []
    for pkg, section, note in l["entries"]:
        g = group_of(pkg, section, note)
        choice = bool(OWNER_CHOICE.search(section))
        sel = ON_BY_DEFAULT.get(g, False) and not (choice and g != "ADS") and pkg not in REMOTE_ESSENTIALS
        items.append([pkg, GROUPS.index(g), 1 if sel else 0, 0, short_label(pkg, note)])
    for pkg, section, note in l["optional"]:
        if NOT_OFFERED.search(note): continue
        items.append([pkg, GROUPS.index(group_of(pkg, section, note)), 0, 1, short_label(pkg, note)])
    out.append(dict(id=l["id"], t=l["title"], h=l["h2"][:160], k=sorted(l["keep"]), f=1 if l["fire"] else 0, e=items))

json.dump(dict(source="cleanyourtv (MIT) via TidyTV rules", lists=out), open(OUT, "w"), separators=(",", ":"), ensure_ascii=False)
print(len(out), "lists", os.path.getsize(OUT), "bytes")
