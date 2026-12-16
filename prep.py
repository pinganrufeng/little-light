"""Turn the web version of Little Light into the Android app's assets/index.html.

- removes things that need the internet or claude.ai (Google Fonts, share button, thumbnail)
- replaces CSS light-dark() and color-mix() (missing in older Android WebViews)
  with plain light rules plus :root[data-theme=dark] override rules
"""
import re

s = open('/home/claude/littlelight/index.html').read()
s = re.sub(r'<link (rel="preconnect"|href="https://fonts)[^>]*>\n', '', s)
s = s.replace('<link rel="artifact-thumbnail" href="thumb.jpg">\n', '')
s = s.replace('    <claude-share></claude-share>\n', '').replace('claude-share{--claude-radius:999px}\n', '')
s = s.replace('font:16px/1.5 Sora,"Noto Sans SC",system-ui',
              'font:16px/1.5 "PingFang SC","OPlusSans 3.0","HarmonyOS Sans SC","MiSans","Noto Sans SC",system-ui')


def split_args(body):
    """Split 'a,b' at the top-level comma (ignoring commas inside parentheses)."""
    depth = 0
    for i, ch in enumerate(body):
        if ch == '(':
            depth += 1
        elif ch == ')':
            depth -= 1
        elif ch == ',' and depth == 0:
            return body[:i].strip(), body[i + 1:].strip()
    raise ValueError(body)


def resolve(value, pick):
    """Replace every light-dark(a,b) in a declaration value with a (pick=0) or b (pick=1)."""
    out, i = '', 0
    while True:
        j = value.find('light-dark(', i)
        if j < 0:
            return out + value[i:]
        out += value[i:j]
        k, depth = j + len('light-dark('), 1
        start = k
        while depth:
            if value[k] == '(':
                depth += 1
            elif value[k] == ')':
                depth -= 1
            k += 1
        a, b = split_args(value[start:k - 1])
        out += (a, b)[pick]
        i = k


def dark_sel(sel):
    sel = sel.strip()
    return ':root[data-theme=dark]' if sel == ':root' else ':root[data-theme=dark] ' + sel


def convert_style(css):
    dark_rules = []

    def rule(m):
        sel, body = m.group(1), m.group(2)
        if 'light-dark(' not in body:
            return m.group(0)
        light_decls, dark_decls = [], []
        for decl in [d for d in body.split(';') if d.strip()]:
            if 'light-dark(' in decl:
                light_decls.append(resolve(decl, 0))
                dark_decls.append(resolve(decl, 1))
            else:
                light_decls.append(decl)
        dark_rules.append(','.join(dark_sel(x) for x in sel.split(',')) + '{' + ';'.join(dark_decls) + '}')
        return sel + '{' + ';'.join(light_decls) + '}'

    css = re.sub(r'([^{}@]+)\{([^{}]*)\}', rule, css)
    return css + ('\n' + '\n'.join(dark_rules) + '\n' if dark_rules else '')


s = re.sub(r'(<style>)(.*?)(</style>)', lambda m: m.group(1) + convert_style(m.group(2)) + m.group(3), s, flags=re.S)

# color-mix() -> fixed colours for light, with dark overrides
mixes = [
    ('color-mix(in srgb,var(--bg) 82%,transparent)', 'rgba(245,241,255,.85)', '.top{background:rgba(16,8,35,.85)}'),
    ('color-mix(in srgb,var(--card) 88%,transparent)', 'rgba(255,255,255,.9)', '.tabs{background:rgba(27,18,53,.92)}'),
    ('color-mix(in srgb,var(--glow) 40%,transparent)', 'rgba(255,217,138,.4)', '.bellb.on{background:rgba(255,217,138,.22);color:#ffd98a}'),
    ('color-mix(in srgb,var(--v) 10%,var(--card))', '#f2ebfe', '.rt.on{background:#2a1a4c}'),
]
extra = []
for a, light, dark in mixes:
    assert a in s, a
    s = s.replace(a, light)
    extra.append(':root[data-theme=dark] ' + dark)
s = s.replace('</head>', '<style>\n' + '\n'.join(extra) + '\n</style>\n</head>', 1)

s = s.replace(':root{color-scheme:light dark;', ':root{color-scheme:light;')
assert 'light-dark(' not in s and 'color-mix(' not in s
assert 'googleapis' not in s and 'claude-share' not in s
open('/home/claude/apk/assets/index.html', 'w').write(s)
print('assets/index.html ready')
