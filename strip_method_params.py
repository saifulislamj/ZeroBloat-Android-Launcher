import os, struct, sys

def strip_class(path):
    data = open(path, "rb").read()
    pos = 8  # magic + minor + major
    cp_count = struct.unpack_from(">H", data, pos)[0]
    pos += 2
    utf8 = {}
    i = 1
    while i < cp_count:
        tag = data[pos]; pos += 1
        if tag == 1:
            ln = struct.unpack_from(">H", data, pos)[0]; pos += 2
            utf8[i] = data[pos:pos+ln].decode("utf-8", errors="ignore"); pos += ln
        elif tag in (3, 4, 9, 10, 11, 12, 17, 18): pos += 4
        elif tag in (5, 6): pos += 8; i += 1
        elif tag in (7, 8, 16, 19, 20): pos += 2
        elif tag == 15: pos += 3
        else: raise ValueError(f"Unknown cp tag {tag}")
        i += 1
    out = bytearray(data[:pos])
    # access_flags(2) + this_class(2) + super_class(2)
    out += data[pos:pos+6]; pos += 6
    # interfaces
    ic = struct.unpack_from(">H", data, pos)[0]; pos += 2
    out += struct.pack(">H", ic) + data[pos:pos+2*ic]; pos += 2*ic
    # fields
    fc = struct.unpack_from(">H", data, pos)[0]; pos += 2
    out += struct.pack(">H", fc)
    for _ in range(fc):
        out += data[pos:pos+6]; pos += 6
        ac = struct.unpack_from(">H", data, pos)[0]; pos += 2
        out += struct.pack(">H", ac)
        for _ in range(ac):
            aname, alen = struct.unpack_from(">HI", data, pos)
            out += data[pos:pos+6+alen]; pos += 6+alen
    # methods: strip MethodParameters attribute
    mc = struct.unpack_from(">H", data, pos)[0]; pos += 2
    out += struct.pack(">H", mc)
    changed = False
    for _ in range(mc):
        out += data[pos:pos+6]; pos += 6
        ac = struct.unpack_from(">H", data, pos)[0]; pos += 2
        kept = []
        for _ in range(ac):
            aname, alen = struct.unpack_from(">HI", data, pos)
            blob = data[pos:pos+6+alen]; pos += 6+alen
            if utf8.get(aname) == "MethodParameters":
                changed = True
            else:
                kept.append(blob)
        out += struct.pack(">H", len(kept))
        for b in kept: out += b
    # class attributes
    out += data[pos:]
    if changed:
        open(path, "wb").write(out)

root = sys.argv[1]
for dp, _, fns in os.walk(root):
    for fn in fns:
        if fn.endswith(".class"):
            strip_class(os.path.join(dp, fn))
print("Stripped JDK25 MethodParameters attributes cleanly.")
