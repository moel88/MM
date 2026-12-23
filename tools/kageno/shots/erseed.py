"""python3 -I tools/kageno/shots/erseed.py [COUNT]
What King Crimson's erased time has whom it is for do (stand/KingCrimsonErase.act) for each seed of its dice, for the
shots' "erseed=N": the first of the three it tries (a skill of theirs, a way gone, a guard put up; the training dummy has
no skill and goes on to the next), and for a way gone how far and which way, seen from its user as they faced: 0 away
from them, 90 to their right, 180 back towards them (the shots' "face=180"). java.util.Random as Java has it.
"""
import sys, math


class Random:
    def __init__(self, seed): self.seed = (seed ^ 0x5DEECE66D) & ((1 << 48) - 1)

    def next(self, bits):
        self.seed = (self.seed * 0x5DEECE66D + 0xB) & ((1 << 48) - 1)
        value = self.seed >> (48 - bits)
        return value - (1 << bits) if value >= 1 << (bits - 1) else value

    def next_int(self, bound):
        value = self.next(31) & 0x7FFFFFFF
        if bound & (bound - 1) == 0: return (bound * value) >> 31
        while True:
            left = value % bound
            if value - left + bound - 1 < 1 << 31: return left
            value = self.next(31) & 0x7FFFFFFF

    def next_double(self): return (((self.next(26) & ((1 << 26) - 1)) << 27) + (self.next(27) & ((1 << 27) - 1))) / (1 << 53)


def shuffled(items, dice):
    items = list(items)
    for i in range(len(items), 1, -1):
        j = dice.next_int(i)
        items[i - 1], items[j] = items[j], items[i - 1]
    return items


for seed in range(int(sys.argv[1]) if len(sys.argv) > 1 else 24):
    dice = Random(seed)
    order = shuffled(('SKILL', 'MOVED', 'GUARDS'), dice)
    line = f'erseed={seed}: {" > ".join(order)}'
    if order[0] == 'MOVED' or order[:2] == ['SKILL', 'MOVED']:
        way, far = dice.next_double() * 360, 2 + 3 * dice.next_double()
        dx, dz = math.cos(math.radians(way)), math.sin(math.radians(way))
        # its user faces north (-z): ahead of them -dz, to their right +dx
        line += f'; {far:.1f} blocks, {math.degrees(math.atan2(dx, -dz)):.0f} deg' + ('' if order[0] == 'MOVED' else ' (the dummy)')
    if order[0] == 'SKILL': line += f'; keys {" > ".join(shuffled("ERT", dice))}'
    print(line)
