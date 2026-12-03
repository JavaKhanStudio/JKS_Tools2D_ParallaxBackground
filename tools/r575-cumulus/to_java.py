"""r575: heaps.frag (the body after CloudsLab.HEAD) as the Java lines of CloudsLab.HEAPS_FRAGMENT, its // comments as
Java comments between the strings, as CUMULUS_FRAGMENT is written. Prints them; the probe reads them back out of
CloudsLab.java (probe.py without --frag).

    python3 tools/r575-cumulus/to_java.py tools/r575-cumulus/heaps.frag
"""
import json
import sys


def java_lines(glsl):
    out = []
    for line in glsl.splitlines():
        if line.lstrip("\t").startswith("//"):
            out.append("\t\t\t" + line.lstrip("\t"))
        else:
            out.append("\t\t\t+ " + json.dumps(line + "\n", ensure_ascii=False).replace("\\t", "\t"))
    return out


if __name__ == "__main__":
    with open(sys.argv[1], encoding="utf-8") as f:
        print("\n".join(java_lines(f.read())) + ";")
