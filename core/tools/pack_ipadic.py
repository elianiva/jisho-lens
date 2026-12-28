"""Packs Kuromoji's IPADIC files into the one little-endian file that jisho.token maps.

Run: python3 -I core/tools/pack_ipadic.py KUROMOJI_IPADIC_DIR OUT
Every section starts on 8 bytes. The header holds the magic, then offset and length per section.
"""
import struct, sys
from array import array
from pathlib import Path

src, out = Path(sys.argv[1]), Path(sys.argv[2])


class Reader:
    def __init__(self, name):
        self.b, self.at = (src / name).read_bytes(), 0

    def take(self, n):
        self.at += n
        assert self.at <= len(self.b)
        return self.b[self.at - n : self.at]

    def int(self):
        return struct.unpack(">i", self.take(4))[0]

    def array(self, code, n):
        a = array(code)
        a.frombytes(self.take(n * a.itemsize))
        a.byteswap()
        return a

    def ints(self):
        return self.array("i", self.int())

    def ints2d(self):
        return [self.ints() for _ in range(self.int())]

    def sparse(self):
        rows = [None] * self.int()
        while (i := self.int()) >= 0:
            rows[i] = self.ints()
        return rows

    def utf(self):
        return self.take(struct.unpack(">H", self.take(2))[0]).decode()

    def strs(self):
        return [self.utf() for _ in range(self.int())]


def string_map(name):
    r = Reader(name)
    b = r.take(r.int())
    n = struct.unpack_from(">i", b)[0]
    rows = []
    for at in struct.unpack_from(f">{n}i", b, 4):
        size = struct.unpack_from(">h", b, at)[0]
        rows.append(b[at + 2 : at + 2 + size].decode())
    return rows


assert sys.byteorder == "little" and array("i").itemsize == 4
trie = Reader("doubleArrayTrie.bin")
assert trie.take(1) == b"\1", "expected a compact trie"
slots, tail_size = trie.int(), trie.int()
base, check, tail = trie.array("i", slots), trie.array("i", slots), trie.array("H", tail_size)

r = Reader("connectionCosts.bin")
size = r.int()
costs = r.array("h", r.int() // 2)
assert len(costs) == size * size

r = Reader("tokenInfoTargetMap.bin")
word_at, words = r.ints(), r.ints()

pos_names, features = string_map("tokenInfoPartOfSpeechMap.bin"), string_map("tokenInfoFeaturesMap.bin")
pos_ids = {s: i for i, s in enumerate(pos_names)}
strings, string_ids = [], {}


def string_id(s):
    if s not in string_ids:
        string_ids[s] = len(strings)
        strings.append(s)
    return string_ids[s]


# left id, right id, cost, part of speech 1 to 4, conjugation form, padding, base form, reading
tokens = bytearray()


def token(left, right, cost, pos, form, base_form, reading):
    tokens.extend(struct.pack("<HHh4BBxII", left, right, cost, *pos, form, string_id(base_form), string_id(reading)))


r = Reader("tokenInfoDictionary.bin")
info = r.take(r.int())
infos, poss, feats = struct.unpack_from(">3i", info, 8)
assert (infos, poss, feats) == (3, 6, 3), (infos, poss, feats)
known = (len(info) - 20) // 24
for _, (left, right, cost, p1, p2, p3, p4, _type, form, b, y, _p) in zip(range(known), struct.iter_unpack(">3h6B3i", info[20 : 20 + known * 24])):
    token(left, right, cost, (p1, p2, p3, p4), form, features[b], features[y])

r = Reader("characterDefinitions.bin")
definitions, mappings, symbols = r.sparse(), r.sparse(), r.strs()
r = Reader("unknownDictionary.bin")
unknown_costs, references = r.ints2d(), r.ints2d()
unknown_features = [r.strs() for _ in range(r.int())]


def pos_id(s):
    if s not in pos_ids:
        pos_ids[s] = len(pos_names)
        pos_names.append(s)
    return pos_ids[s]


# invoke, group, two bytes of padding, first unknown word, unknown word count
categories, next_word = bytearray(), known
for definition, ids in zip(definitions, references):
    categories += struct.pack("<BBxxII", definition[0], definition[1], next_word, len(ids))
    for i in ids:
        f = unknown_features[i] + ["*"] * 9
        token(*unknown_costs[i][:3], [pos_id(x) for x in f[:4]], pos_id(f[5]), f[6], f[7])
        next_word += 1
assert len(pos_names) <= 256

# Each UTF-16 unit picks one distinct list of categories: a count, then up to seven of them.
default = (symbols.index("DEFAULT"),)
lists, list_ids, chars = [], {}, bytearray()
for c in range(0x10000):
    cats = tuple(mappings[c]) if c < len(mappings) and mappings[c] is not None else default
    if cats not in list_ids:
        list_ids[cats] = len(lists)
        lists.append(cats)
    chars.append(list_ids[cats])
assert max(map(len, lists)) <= 7
char_lists = b"".join(bytes([len(l), *l]).ljust(8, b"\0") for l in lists)


def table(rows):
    data, at = bytearray(), array("I", [0])
    for s in rows:
        data += s.encode()
        at.append(len(data))
    return at.tobytes(), bytes(data)


sections = [
    base.tobytes(), check.tobytes(), tail.tobytes(), costs.tobytes(), word_at.tobytes(), words.tobytes(),
    bytes(tokens), bytes(chars), char_lists, bytes(categories), *table(pos_names), *table(strings),
]
blob = bytearray(b"JLIPA001" + bytes(8 * len(sections)))
for i, s in enumerate(sections):
    blob += bytes(-len(blob) % 8)
    struct.pack_into("<II", blob, 8 + 8 * i, len(blob), len(s))
    blob += s
out.write_bytes(blob)
print(f"{len(blob):,} bytes: {slots} trie slots, {size} connection ids, {known} words, {next_word - known} unknown words, {len(strings)} strings")
