"""
Compose Feather (gen1) named mappings onto Calamus intermediary gen2.

Output: a tiny v2 file `intermediary(gen2) -> named(feather gen1)`, so the
existing 1.8.9 sources (written against feather gen1 names) compile unchanged
while the remapped jar targets Calamus gen2 intermediary, which is what
OneClient / current Ornithe use at runtime.

Usage: python compose_mappings.py <feather-gen1-v2.jar> <calamus-gen1-v2.jar> <calamus-gen2-v2.jar> <out.jar>
"""
import re
import sys
import zipfile


def read_tiny(path):
    with zipfile.ZipFile(path) as z:
        return z.read("mappings/mappings.tiny").decode("utf-8").splitlines()


def parse_calamus(lines):
    """official -> intermediary. Returns (classes, fields, methods) keyed by official names."""
    classes, fields, methods = {}, {}, {}
    owner = None
    for line in lines[1:]:
        parts = line.split("\t")
        if parts[0] == "c":
            owner = parts[1]
            classes[owner] = parts[2]
        elif len(parts) >= 5 and parts[0] == "" and parts[1] in ("f", "m"):
            kind, desc, off, inter = parts[1], parts[2], parts[3], parts[4]
            (fields if kind == "f" else methods)[(owner, off, desc)] = inter
    return classes, fields, methods


DESC_CLASS = re.compile(r"L([^;]+);")


def remap_desc(desc, cmap):
    return DESC_CLASS.sub(lambda m: "L" + cmap.get(m.group(1), m.group(1)) + ";", desc)


def main():
    feather, cal1, cal2, out = sys.argv[1:5]
    c1_cls, c1_fld, c1_mth = parse_calamus(read_tiny(cal1))
    c2_cls, c2_fld, c2_mth = parse_calamus(read_tiny(cal2))

    # gen1 intermediary -> official
    i1_to_off = {v: k for k, v in c1_cls.items()}
    i1_fld = {}
    for (owner, off, desc), inter in c1_fld.items():
        i1_fld[(c1_cls.get(owner, owner), inter, remap_desc(desc, c1_cls))] = (off, desc)
    i1_mth = {}
    for (owner, off, desc), inter in c1_mth.items():
        i1_mth[(c1_cls.get(owner, owner), inter, remap_desc(desc, c1_cls))] = (off, desc)

    # gen1 member intermediary names are unique per member family: name -> declaring (owner, official name, desc)
    i1_global = {}
    for (owner, off, desc), inter in c1_fld.items():
        i1_global[("f", inter)] = (owner, off, desc)
    for (owner, off, desc), inter in c1_mth.items():
        i1_global[("m", inter)] = (owner, off, desc)

    def cls_i1_to_i2(name):
        off = i1_to_off.get(name, name)
        return c2_cls.get(off, off)

    i1_to_i2_cls = {i1: c2_cls.get(off, off) for i1, off in i1_to_off.items()}

    out_lines = ["tiny\t2\t0\tintermediary\tnamed"]
    owner_i1 = None
    owner_off = None
    missing = 0
    skipping = False
    for line in read_tiny(feather)[1:]:
        parts = line.split("\t")
        if parts[0] == "c":
            skipping = False
            owner_i1 = parts[1]
            owner_off = i1_to_off.get(owner_i1, owner_i1)
            out_lines.append("c\t%s\t%s" % (cls_i1_to_i2(owner_i1), parts[2]))
        elif len(parts) >= 5 and parts[0] == "" and parts[1] in ("f", "m"):
            skipping = False
            kind, desc_i1, name_i1, named = parts[1], parts[2], parts[3], parts[4]
            table1, table2 = (i1_fld, c2_fld) if kind == "f" else (i1_mth, c2_mth)
            hit = table1.get((owner_i1, name_i1, desc_i1))
            decl = i1_global.get((kind, name_i1)) if re.match(r"^[fm]_\d+$", name_i1) else None
            if hit or decl:
                off_name, off_desc = hit if hit else decl[1:]
                name_i2 = table2.get((owner_off, off_name, off_desc))
                if name_i2 is None and decl:
                    name_i2 = table2.get(decl)
                if name_i2 is None:
                    # cannot place it in gen2 reliably: leave it unnamed rather than guess
                    missing += 1
                    skipping = True
                    continue
            elif re.match(r"^[fm]_\d+$", name_i1):
                missing += 1
                skipping = True
                continue
            else:
                # not obfuscated in gen1 and unknown to gen2: it is inherited/identical, nothing to map
                skipping = True
                continue
            out_lines.append("\t%s\t%s\t%s\t%s" % (kind, remap_desc(desc_i1, i1_to_i2_cls), name_i2, named))
        elif not skipping:
            # params, locals and comments are index based: keep as is
            out_lines.append(line)

    # Gen2 gives a whole override family (interface + implementations) one intermediary name,
    # where gen1 often had separate ones. Use one feather name per gen2 family and declare it
    # on every class gen2 lists it on, otherwise tiny-remapper reports naming conflicts.
    family = {}
    for line in out_lines[1:]:
        parts = line.split("\t")
        if len(parts) >= 5 and parts[0] == "" and parts[1] in ("f", "m") and parts[3] != parts[4]:
            family.setdefault((parts[1], parts[3]), parts[4])
    emitted = set()
    cur = None
    fixed = [out_lines[0]]
    for line in out_lines[1:]:
        parts = line.split("\t")
        if parts[0] == "c":
            cur = parts[1]
        elif len(parts) >= 5 and parts[0] == "" and parts[1] in ("f", "m"):
            parts[4] = family.get((parts[1], parts[3]), parts[4])
            emitted.add((cur, parts[1], parts[3]))
            line = "\t".join(parts)
        fixed.append(line)
    out_lines = fixed
    extra = {}
    for kind, c2_table in (("f", c2_fld), ("m", c2_mth)):
        for (owner_off, off, desc), name_i2 in c2_table.items():
            named = family.get((kind, name_i2))
            owner_i2 = c2_cls.get(owner_off, owner_off)
            if named and (owner_i2, kind, name_i2) not in emitted:
                extra.setdefault(owner_i2, []).append("\t%s\t%s\t%s\t%s" % (kind, remap_desc(desc, c2_cls), name_i2, named))
    if extra:
        final = [out_lines[0]]
        cur = None
        for line in out_lines[1:]:
            if line.startswith("c\t"):
                if cur in extra:
                    final.extend(extra.pop(cur))
                cur = line.split("\t")[1]
            final.append(line)
        if cur in extra:
            final.extend(extra.pop(cur))
        for owner, lines in extra.items():
            final.append("c\t%s\t%s" % (owner, owner))
            final.extend(lines)
        print("added %d family member names" % (len(final) - len(out_lines)))
        out_lines = final

    # Realms API classes keep their real names in gen1 but gen2 gives some overrides intermediary
    # names, which makes the reverse (named -> intermediary) mapping ambiguous. Nothing here uses
    # Realms, so leave those members with their gen2 names.
    cleaned = []
    cur = None
    drop = False
    for line in out_lines:
        parts = line.split("\t")
        if parts[0] == "c":
            cur = parts[1]
            drop = False
        elif len(parts) >= 5 and parts[0] == "" and parts[1] in ("f", "m"):
            drop = cur is not None and cur.startswith("net/minecraft/realms/") and re.match(r"^[fm]_\d+$", parts[3]) is not None
        if not drop:
            cleaned.append(line)
    out_lines = cleaned

    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("mappings/mappings.tiny", "\n".join(out_lines) + "\n")
    print("wrote %s (%d lines, %d members without gen2 match)" % (out, len(out_lines), missing))


if __name__ == "__main__":
    main()
