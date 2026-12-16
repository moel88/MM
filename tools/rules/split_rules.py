#!/usr/bin/env python3
"""Splits the old one-file CLAUDE.md into a short CLAUDE.md and the files under rules/.

Why: CLAUDE.md is put into the context of every step of a Claude Code session. At 1.1 MB the old file cost
several hundred thousand tokens a step. The rules of one feature are only needed while that feature is worked
on, so they live in rules/ and are read on demand; CLAUDE.md keeps the rules of every task and the index.

Nothing is rewritten: every line of the old file is moved as it stands. Only headers and the index are new.

    python3 -I tools/rules/split_rules.py OLD_CLAUDE.md            # write CLAUDE.md, rules/, .claude/rules/
    python3 -I tools/rules/split_rules.py --check OLD_CLAUDE.md    # is every old line still there, once?

OLD_CLAUDE.md is a one-file CLAUDE.md, e.g. `git show BRANCH:CLAUDE.md > /tmp/old.md` of a branch that still
edits the old file. Writing replaces the rules/ files: look at `git diff` afterwards, since rules written
straight into rules/ after the split are not in an old file. A new item of the old file that this script does
not know stops it: add the item to TOP (or to SUB) below.
"""
import collections
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
KEEP = 'CLAUDE.md'

# The head of an item's bold title -> its file under rules/ (the longest head wins).
TOP = {
    '캐릭터마다 체력이 다르다': 'common/health.md',
    '기본 모션': 'common/base-motion.md',
    '시프트 잠금': 'common/shift-lock.md',
    '전투 엔진': 'common/engine.md',
    '모든 캐릭터의 키 컨셉': KEEP,
    '불·연기는 카메라를 따라 돌지 않게': KEEP,
    '모션은 60fps로 부드럽게': KEEP,
    '쿨타임은 스킬이 끝난 뒤에 돈다': 'common/cooldowns.md',
    '긴 쿨타임': 'common/cooldowns.md',
    '무력화': 'common/hit-reactions.md',
    '평타 경직': 'common/hit-reactions.md',
    '컷씬 스킬은 먼저 하늘색으로 빛나고': 'common/cutscene-glow.md',
    '죽으면 사망 화면 없이': 'common/death-respawn.md',
    '서버 감속이 시야를 흔들지 않게': 'common/view.md',
    '맞을 때 화면이 기울지 않는다': 'common/view.md',
    '히트 수 표시': 'ui/hit-counter.md',
    '쿨타임 표시': 'ui/cooldown-hud.md',
    '인컴뱃(위험) 배너': 'ui/danger-banner.md',
    '스탠드 뽑기': 'ui/gacha.md',
    'ESC 메뉴': 'ui/menu.md',
    '왼쪽 아래 메뉴 버튼': 'ui/menu.md',
    '플레이어 목록': 'ui/player-list.md',
    '`/botand vanilla`': 'world/vanilla-command.md',
    '운석': 'world/meteor.md',
    '스탠드 스킨': 'stands/skins.md',
    '스탠드가 쉬는 동안의 동작': 'stands/idle.md',
    '스탠드 화살': 'stands/arrow.md',
    '평타는 4타로 끝난다': 'kageno.md',
    'R은 넉백이 없다': 'kageno.md',
    'T홀드는': 'kageno.md',
    '아토믹(G)이 터질 때는': 'kageno.md',
    'E는 연속 찌르기 동안': 'kageno.md',
    'R이 끝나면 바로': 'kageno.md',
    '평타 소리는 타격 순간에 들린다': 'kageno.md',
    '아토믹 더미': 'kageno.md',
    'E 소리는 사용자가 보낸 녹음이다': 'kageno.md',
    '스타플래티나 모델': 'star-platinum/model.md',
    '스타플래티나 스탠드': 'star-platinum/summon.md',
    '스타플래티나 평타': 'star-platinum/m1.md',
    '스타플래티나 러시': 'star-platinum/e-rush.md',
    '스타플래티나 강펀치': 'star-platinum/r-punch.md',
    '스타플래티나 스타 핑거': 'star-platinum/t-finger.md',
    '스타플래티나 흡입': 'star-platinum/y-inhale.md',
    '스타플래티나 비트다운': 'star-platinum/g-beatdown.md',
    '스타플래티나 시간 정지': 'star-platinum/h-timestop.md',
    '골드 익스피리언스 모델': 'gold-experience/model.md',
    '골드 익스피리언스 스탠드': 'gold-experience/summon.md',
    '골드 익스피리언스 평타': 'gold-experience/m1.md',
    '골드 익스피리언스 무다 러시': 'gold-experience/e-rush.md',
    '골드 익스피리언스 감각폭주': 'gold-experience/r-senses.md',
    '골드 익스피리언스 생명 부여': 'gold-experience/t-life.md',
    '골드 익스피리언스 치유': 'gold-experience/y-heal.md',
    '골드 익스피리언스 비트다운': 'gold-experience/g-beatdown.md',
    '골드 익스피리언스 생명의 나무': 'gold-experience/h-tree.md',
    '크레이지 다이아몬드 모델': 'crazy-diamond/model.md',
    '크레이지 다이아몬드 스탠드': 'crazy-diamond/summon.md',
    '크레이지 다이아몬드 평타': 'crazy-diamond/m1.md',
    '크레이지 다이아몬드 도라 러시': 'crazy-diamond/e-rush.md',
    '크레이지 다이아몬드 되돌아오는 한 방': 'crazy-diamond/r-return.md',
    '크레이지 다이아몬드 피 뿌리기': 'crazy-diamond/t-blood.md',
    '크레이지 다이아몬드 수복 모드': 'crazy-diamond/y-restore.md',
    '크레이지 다이아몬드 비트다운': 'crazy-diamond/g-beatdown.md',
    '크레이지 다이아몬드 부수고 되돌리기': 'crazy-diamond/h-break.md',
    '이소상': 'isosang/base.md',
    '엑스 차라': 'xchara/base.md',
    '보스 (모든 보스의 기본 메커니즘)': 'boss/base.md',
    '쿠죠 죠타로 보스': 'boss/jotaro.md',
    '엑스 차라 보스': 'boss/xchara.md',
    '사무라이': 'samurai.md',
    # The items under '## 맵'.
    '메인 맵은': 'world/map.md',
    'Azure Garden v1.4': 'world/map.md',
    '2.49.0에서 새로 만든 블록은 뺐다': 'world/map.md',
    '보탠드 해안 마을': 'world/map.md',
    '리소스팩으로 안 되는 것은 모두 모드로 만든다': KEEP,
    '셰이더를 권장한다': 'world/map.md',
    '맵의 트인 정도': 'world/map.md',
    '보탠드 모래시계 섬': 'world/map.md',
}

# The two characters whose rules are one item: the head of each part under it -> its file.
SUB = {
    'isosang/base.md': {
        '평타 (': 'isosang/m1.md',
        'E: 강화 평타': 'isosang/e-empower.md',
        'R: 거대한 검 베기': 'isosang/r-sweep.md',
        'H: 검진': 'isosang/h-formation.md',
        'H 게이지': 'isosang/h-gauge.md',
        'H 재입력': 'isosang/h-finale.md',
        'Z: 검진 이동': 'isosang/z-step.md',
        '회풍만검': 'isosang/volley.md',
        'T: 돌진 베기': 'isosang/t-lunge.md',
        'Y: 검의 감옥': 'isosang/y-cage.md',
        'G: 궁극기': 'isosang/g-ultimate.md',
        '관절': 'isosang/joints.md',
        '서 있는 자세': 'isosang/idle.md',
        '검 (': 'isosang/base.md',
    },
    'xchara/base.md': {
        '칼:': 'xchara/base.md',
        '들기:': 'xchara/base.md',
        '내가 정한 것': 'xchara/base.md',
        '**H는 보스 전용이다**': 'xchara/base.md',
        '**Q가 꺼져 있으면 패널을 만질 수 없다**': 'xchara/base.md',
        '서 있는 자세': 'xchara/idle.md',
        '평타 (': 'xchara/m1.md',
        'Z: 순간이동': 'xchara/z-teleport.md',
        'Q: 해킹 모드': 'xchara/q-hack.md',
        'E: 복구': 'xchara/qon-e-heal.md',
        'R: 분신': 'xchara/qon-r-clone.md',
        'T: 약화': 'xchara/qon-t-weaken.md',
        'Y: 끌어오기': 'xchara/qon-y-pull.md',
        'G: 검무': 'xchara/qon-g-sworddance.md',
        'H: 지형 삭제': 'xchara/qon-h-erase.md',
        'Q를 끈 E': 'xchara/qoff-e-slash.md',
        'Q를 끈 R': 'xchara/qoff-r-stab.md',
        'Q를 끈 T': 'xchara/qoff-t-knife.md',
        'Q를 끈 Y': 'xchara/qoff-y-shot.md',
        'Q를 끈 G': 'xchara/qoff-g-overwrite.md',
        'Q를 끈 H': 'xchara/qoff-h-xslash.md',
    },
}

# The index of CLAUDE.md: (heading, folder, [(file, what it holds)]). Every file under rules/ is here once.
INDEX = [
    ('전투 공통', 'common/', [
        ('engine.md', '전투 엔진(퍼펙트 가드·회피·판정·지연 보정·예측, 엔진으로 옮긴 평타와 스킬)'),
        ('cooldowns.md', '쿨타임은 스킬이 끝난 뒤에 돈다, 긴 쿨타임(아토믹·시간 정지·비트다운)'),
        ('hit-reactions.md', '무력화, 평타 경직'),
        ('cutscene-glow.md', '컷씬 스킬은 하늘색으로 빛난 뒤 시전'),
        ('health.md', '캐릭터마다 다른 체력'),
        ('death-respawn.md', '죽음과 자동 부활'),
        ('base-motion.md', '기본 모션(서기·걷기·달리기·대시·맨손 평타)'),
        ('shift-lock.md', '시프트 잠금'),
        ('view.md', '시야 배율과 맞을 때의 화면'),
    ]),
    ('화면', 'ui/', [
        ('hit-counter.md', '히트 수 표시'),
        ('cooldown-hud.md', '쿨타임 표시'),
        ('danger-banner.md', '인컴뱃(위험) 배너'),
        ('gacha.md', '스탠드 뽑기'),
        ('menu.md', 'ESC 메뉴와 왼쪽 아래 메뉴 버튼'),
        ('player-list.md', '플레이어 목록'),
    ]),
    ('스탠드 공통', 'stands/', [
        ('skins.md', '스탠드 스킨'),
        ('idle.md', '스탠드가 쉬는 동안의 동작'),
        ('arrow.md', '스탠드 화살(가슴에 꽂아 스탠드를 얻음)'),
    ]),
    ('월드', 'world/', [
        ('map.md', '맵(Azure Garden, 해안 마을, 모래시계 섬, 셰이더, 트인 정도)'),
        ('meteor.md', '운석·운석 곡괭이·제작소·스탠드 화살 제작'),
        ('vanilla-command.md', '`/botand vanilla`'),
    ]),
    ('카게노', '', [
        ('kageno.md', '평타 4타, E, R, T홀드, 아토믹(G)과 아토믹 더미, 평타·E 소리'),
    ]),
    ('스타플래티나', 'star-platinum/', [
        ('model.md', '모델'), ('summon.md', '스탠드(Q 소환)'), ('m1.md', '평타'), ('e-rush.md', 'E 러시'),
        ('r-punch.md', 'R 강펀치'), ('t-finger.md', 'T 스타 핑거'), ('y-inhale.md', 'Y 흡입'),
        ('g-beatdown.md', 'G 비트다운'), ('h-timestop.md', 'H 시간 정지'),
    ]),
    ('골드 익스피리언스', 'gold-experience/', [
        ('model.md', '모델'), ('summon.md', '스탠드(Q 소환)'), ('m1.md', '평타'), ('e-rush.md', 'E 무다 러시'),
        ('r-senses.md', 'R 감각폭주'), ('t-life.md', 'T 생명 부여'), ('y-heal.md', 'Y 치유'),
        ('g-beatdown.md', 'G 비트다운(7페이지 무다)'), ('h-tree.md', 'H 생명의 나무'),
    ]),
    ('크레이지 다이아몬드', 'crazy-diamond/', [
        ('model.md', '모델'), ('summon.md', '스탠드(Q 소환)'), ('m1.md', '평타'), ('e-rush.md', 'E 도라 러시'),
        ('r-return.md', 'R 되돌아오는 한 방'), ('t-blood.md', 'T 피 뿌리기·유리병'), ('y-restore.md', 'Y 수복 모드'),
        ('g-beatdown.md', 'G 비트다운'), ('h-break.md', 'H 부수고 되돌리기'),
    ]),
    ('이소상', 'isosang/', [
        ('base.md', '캐릭터 소개와 검 모델'), ('idle.md', '서 있는 자세'), ('joints.md', '관절(모든 모션)'),
        ('m1.md', '평타'), ('e-empower.md', 'E 강화 평타'), ('r-sweep.md', 'R 거대한 검 베기'),
        ('t-lunge.md', 'T 돌진 베기'), ('y-cage.md', 'Y 검의 감옥'), ('g-ultimate.md', 'G 궁극기'),
        ('h-formation.md', 'H 검진'), ('h-gauge.md', 'H 게이지'), ('h-finale.md', 'H 재입력(검진 마무리)'),
        ('z-step.md', 'Z 검진 이동'), ('volley.md', '회풍만검(검진 위의 평타)'),
    ]),
    ('엑스 차라', 'xchara/', [
        ('base.md', '캐릭터 소개, 칼, H는 보스 전용, Q가 꺼지면 패널 없음'), ('idle.md', '서 있는 자세'),
        ('m1.md', '평타'), ('q-hack.md', 'Q 해킹 모드'), ('z-teleport.md', 'Z 순간이동'),
        ('qon-e-heal.md', 'Q 켠 E 복구'), ('qon-r-clone.md', 'Q 켠 R 분신'), ('qon-t-weaken.md', 'Q 켠 T 약화'),
        ('qon-y-pull.md', 'Q 켠 Y 끌어오기'), ('qon-g-sworddance.md', 'G 검무'),
        ('qon-h-erase.md', 'Q 켠 H 지형 삭제'), ('qoff-e-slash.md', 'Q 끈 E 칼날 베기'),
        ('qoff-r-stab.md', 'Q 끈 R 오염 찌르기'), ('qoff-t-knife.md', 'Q 끈 T 오염 나이프'),
        ('qoff-y-shot.md', 'Q 끈 Y 칼날 발사'), ('qoff-g-overwrite.md', 'Q 끈 G 덮어쓰기 강타'),
        ('qoff-h-xslash.md', 'Q 끈 H X 대참격'),
    ]),
    ('보스', 'boss/', [
        ('base.md', '모든 보스의 기본 메커니즘'), ('jotaro.md', '쿠죠 죠타로 보스'), ('xchara.md', '엑스 차라 보스'),
    ]),
    ('사무라이(테스트용)', '', [
        ('samurai.md', 'G 일섬'),
    ]),
]

# .claude/rules/: a few lines that Claude Code loads when it opens a matching file. They only point at rules/.
POINTERS = [
    ('engine', ['src/**/engine/*.java', 'src/**/combat/*.java'], '전투 엔진·전투 공통', '`rules/common/`'),
    ('kageno', ['src/**/kageno/*.java', 'src/**/atomic/*.java', 'src/**/Kageno*.java'], '카게노', '`rules/kageno.md`'),
    ('star-platinum', ['src/**/StarPlatinum*.java', 'src/**/client/stand/Stand*.java', 'src/**/client/stand/Star*.java'],
     '스타플래티나(또는 스탠드 공통)', '`rules/star-platinum/`(스탠드 공통은 `rules/stands/`)'),
    ('gold-experience', ['src/**/Gold*.java'], '골드 익스피리언스', '`rules/gold-experience/`'),
    ('crazy-diamond', ['src/**/CrazyDiamond*.java', 'src/**/Diamond*.java'], '크레이지 다이아몬드', '`rules/crazy-diamond/`'),
    ('isosang', ['src/**/isosang/*.java'], '이소상', '`rules/isosang/`'),
    ('xchara', ['src/**/xchara/*.java'], '엑스 차라', '`rules/xchara/`'),
    ('boss', ['src/**/boss/*.java'], '보스', '`rules/boss/`'),
    ('samurai', ['src/**/samurai/*.java'], '사무라이', '`rules/samurai.md`'),
    ('gacha', ['src/**/gacha/*.java'], '스탠드 뽑기', '`rules/ui/gacha.md`'),
    ('meteor', ['src/**/meteor/*.java'], '운석', '`rules/world/meteor.md`'),
    ('map', ['src/**/map/*.java', 'src/**/terrain/*.java', 'src/**/town/*.java'], '맵', '`rules/world/map.md`'),
]

SPLIT_NOTE = (
    "**규칙은 나뉘어 있다** (2026-12-16, 사용자 요청: '사용량 획기적으로 줄이고 싶은데', '이제 사용량을 줄이는 작업을 하자'). "
    "이 파일은 작업 한 걸음마다 다시 읽히므로 모든 작업에 걸치는 규칙과 차례표만 둔다. 기능별 규칙은 `rules/` 아래 파일에 글자 그대로 옮겼다"
    "(지운 규칙은 없다). 위 문단의 '이 파일'은 기능별 규칙에서는 그 기능의 `rules/` 파일이다: 기능의 규칙을 바꾸거나 더하면 그 파일에 지금 규칙만 "
    "적고, 새 스킬·새 캐릭터·새 기능은 `rules/`에 새 파일을 만들어 아래 차례표에 한 줄을 더한다. 이 파일에 기능별 규칙을 다시 적지 않는다."
)

INDEX_INTRO = [
    "기능별 규칙은 `rules/` 아래 파일에 있다. **어떤 기능의 코드·리소스·도구를 고치거나 그 기능에 대해 답하기 전에, 아래 차례표에서 그 기능의 "
    "파일을 찾아 끝까지 읽는다. 읽지 않은 기능은 고치지 않는다.** 걸리는 기능이 여럿이면 모두 읽고, 관계없는 파일은 읽지 않는다(사용량). "
    "한 줄이 아주 긴 파일이 많고, 긴 파일은 한 번에 다 읽히지 않는다: 끝까지 이어 읽고, 앞부분이나 `grep`에 걸린 줄만 보고 판단하지 않는다.",
    "",
    "- 새 캐릭터나 새 스킬·평타를 만들 때는 그 캐릭터의 파일과 함께 `rules/common/`의 `engine.md`·`cooldowns.md`·`hit-reactions.md`, "
    "`rules/ui/`의 `hit-counter.md`·`cooldown-hud.md`도 읽는다. 새 캐릭터는 `rules/common/health.md`, 컷씬 스킬은 "
    "`rules/common/cutscene-glow.md`, 스탠드는 `rules/stands/`도 읽는다.",
    "- 한 캐릭터를 처음 만지는 세션은 그 캐릭터의 `summon.md`(이소상·엑스 차라는 `base.md`)도 읽는다.",
    "- 다른 문서나 코드가 '`CLAUDE.md`의 …'라고 가리키는 항목도 이 파일들에 있다(이름으로 찾기: `grep -rl '이름' rules/`). 파일 안의 "
    "'위'·'아래'는 옛 한 파일에서의 순서이고, 파일 머리에 앞뒤 파일이 적혀 있다.",
    "- 옛 한 파일짜리 `CLAUDE.md`를 고친 브랜치를 합칠 때는 `tools/rules/split_rules.py`(머리말에 쓰는 법)로 다시 나눈다.",
]

ALWAYS = "늘 지키는 규칙(모든 캐릭터·모든 스킬):"
MAP_NOTE = "맵의 규칙은 `rules/world/map.md`에 있다. 맵·맵 도구·맵 블록을 고치기 전에 끝까지 읽는다."


def fail(message):
    sys.exit('split_rules: ' + message)


def indent(line):
    return len(line) - len(line.lstrip(' '))


def pick(table, head, what):
    """The file of the item whose text starts with a key of the table (the longest key wins)."""
    keys = [key for key in table if head.startswith(key)]
    if not keys:
        fail('모르는 항목이다(TOP이나 SUB에 더한다): ' + what[:100])
    return table[max(keys, key=len)]


def items(lines, depth):
    """Cuts lines into items: each starts with '- ' at the given depth and holds the deeper lines after it."""
    out = []
    for line in lines:
        if not line.strip():
            continue
        if indent(line) == depth and line.lstrip().startswith('- '):
            out.append([line])
        elif out and indent(line) > depth:
            out[-1].append(line)
        else:
            fail('항목 밖의 줄: ' + line[:100])
    return out


def parse(text):
    """The old file as (preface, chunks, effects, motion): chunks are (file, section, lines) in the old order."""
    lines = text.split('\n')
    heads = [i for i, line in enumerate(lines) if line.startswith('#')]
    names = ['# 작업 규칙', '## 기능별 규칙', '## 맵', '## 이펙트 제작 기준', '## 애니메이션 제작 기준']
    if len(heads) != len(names) or any(not lines[i].startswith(n) for i, n in zip(heads, names)):
        fail('제목이 옛 CLAUDE.md의 다섯(%s)이 아니다' % ', '.join(names))
    a, b, c, d, e = heads
    chunks = []
    for section, body in ((lines[b], lines[b + 1:c]), (lines[c], lines[c + 1:d])):
        for item in items(body, 0):
            title = re.match(r'- \*\*(.+?)\*\*', item[0])
            if not title:
                fail('굵은 이름이 없는 항목: ' + item[0][:100])
            dest = pick(TOP, title.group(1), item[0])
            if dest in SUB:
                chunks.append((dest, section, item[:1]))
                for part in items(item[1:], 2):
                    chunks.append((pick(SUB[dest], part[0].strip()[2:], part[0]), section, part))
            else:
                chunks.append((dest, section, item))
    return lines[a + 1:b], chunks, lines[d:e], lines[e:], lines[b], lines[c]


def listed():
    return [folder + name for _, folder, files in INDEX for name, _ in files]


def title_of(dest):
    for heading, folder, files in INDEX:
        for name, what in files:
            if folder + name == dest:
                return heading + ': ' + what
    fail('차례표(INDEX)에 없는 파일: ' + dest)


def build(text):
    """The new files as {path under the repository: text}."""
    preface, chunks, effects, motion, features, world = parse(text)
    used = [dest for dest, _, _ in chunks if dest != KEEP]
    if set(used) != set(listed()) or len(listed()) != len(set(listed())):
        fail('차례표(INDEX)와 나눈 파일이 다르다: %s' % sorted(set(used) ^ set(listed())))
    out = {}
    for dest in dict.fromkeys(used):
        where = [i for i, chunk in enumerate(chunks) if chunk[0] == dest]
        section = chunks[where[0]][1].lstrip('# ')
        note = "> 옛 `CLAUDE.md`의 '%s'에서 글자 그대로 옮긴 규칙이다. 모든 작업의 규칙과 차례표는 `CLAUDE.md`에 있다." % section
        if where == list(range(where[0], where[-1] + 1)):
            before = next((chunks[i][0] for i in range(where[0] - 1, -1, -1) if chunks[i][0] != KEEP), None)
            after = next((chunks[i][0] for i in range(where[-1] + 1, len(chunks)) if chunks[i][0] != KEEP), None)
            around = ["앞은 `rules/%s`" % before if before else '', "뒤는 `rules/%s`" % after if after else '']
            note += ' 옛 순서로 %s.' % ', '.join(x for x in around if x)
        for parent, table in SUB.items():
            if dest != parent and dest in table.values():
                note += " 이 글의 항목은 `rules/%s`의 캐릭터 항목 아래에 딸린 것이다." % parent
        body = [line for i in where for line in chunks[i][2]]
        out['rules/' + dest] = '\n'.join(['# ' + title_of(dest), '', note, ''] + body) + '\n'
    kept = {key: [line for dest, section, lines in chunks if dest == KEEP and section == key for line in lines]
            for key in (features, world)}
    first = next(i for i, line in enumerate(preface) if line.strip())
    page = ['# 작업 규칙'] + preface[:first + 1] + ['', SPLIT_NOTE] + preface[first + 1:]
    page += [features, ''] + INDEX_INTRO + ['', ALWAYS, ''] + kept[features] + ['', '차례표(`rules/` 아래):', '']
    for heading, folder, files in INDEX:
        if folder:
            page.append('- %s `rules/%s`: %s' % (heading, folder, ' · '.join('`%s` %s' % f for f in files)))
        else:
            page.append('- %s: %s' % (heading, ' · '.join('`rules/%s` %s' % f for f in files)))
    page += ['', world, '', MAP_NOTE, ''] + kept[world] + [''] + effects + motion
    out['CLAUDE.md'] = '\n'.join(page)
    for name, paths, who, where in POINTERS:
        out['.claude/rules/%s.md' % name] = '\n'.join(
            ['---', 'paths:'] + ['  - "%s"' % p for p in paths] + ['---', '',
             '%s의 파일이다. 고치기 전에 `CLAUDE.md`의 차례표에서 맡은 기능의 파일(%s)을 찾아 끝까지 읽는다. 이미 읽었으면 다시 읽지 않는다.'
             % (who, where), ''])
    return out


def check(text, root):
    """Every line of the old file is in the new files exactly as often as it was, under the item it was under."""
    old = text.split('\n')
    files = [root / 'CLAUDE.md'] + sorted((root / 'rules').rglob('*.md'))
    new = {path: path.read_text(encoding='utf-8').split('\n') for path in files}
    want = collections.Counter(line for line in old if line.strip())
    have = collections.Counter(line for lines in new.values() for line in lines if line in want)
    missing = {line: n - have[line] for line, n in want.items() if have[line] < n}
    twice = {line: have[line] - n for line, n in want.items() if have[line] > n}
    for name, lines in (('빠진 줄', missing), ('겹친 줄', twice)):
        for line in list(lines)[:20]:
            print('%s: %s' % (name, line[:120]))
    # A line under an item (deeper than its item) must still follow the old line it followed.
    spots = collections.defaultdict(list)
    for i, line in enumerate(old):
        spots[line].append(i)
    torn = 0
    for path, lines in new.items():
        last = None
        for line in lines:
            if line not in want:
                continue
            at = spots[line]
            here = next((i for i in at if last is not None and i == last + 1), at[0])
            parted = path.parent.name in ('isosang', 'xchara')
            if indent(line) > (2 if parted else 0) and here != (last or 0) + 1 and path.name != 'CLAUDE.md':
                torn += 1
                print('제 항목에서 떨어진 줄 (%s): %s' % (path.relative_to(root), line[:100]))
            last = here
    moved = sum(len(line) for path, lines in new.items() if path.name != 'CLAUDE.md' for line in lines if line in want)
    print('옛 파일: %d줄(빈 줄 빼고 %d줄), %d자' % (text.count('\n'), sum(want.values()), len(text)))
    print('새 CLAUDE.md: %d줄, %d자, %d바이트' % (len(new[files[0]]) - 1, len('\n'.join(new[files[0]])),
                                          len('\n'.join(new[files[0]]).encode())))
    print('rules/: 파일 %d개, 옮긴 글 %d자' % (len(files) - 1, moved))
    if missing or twice or torn:
        fail('빠진 줄 %d, 겹친 줄 %d, 떨어진 줄 %d' % (len(missing), len(twice), torn))
    print('확인: 옛 파일의 모든 줄이 새 파일들에 글자 그대로 한 번씩 있다.')


def main(args):
    checking = '--check' in args
    paths = [a for a in args if a != '--check']
    if len(paths) != 1:
        fail(__doc__)
    text = pathlib.Path(paths[0]).read_text(encoding='utf-8')
    if not checking:
        for name, body in build(text).items():
            path = ROOT / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(body, encoding='utf-8')
        print('쓴 파일: %d개' % len(build(text)))
    check(text, ROOT)


if __name__ == '__main__':
    main(sys.argv[1:])
