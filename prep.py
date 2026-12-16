import re
s=open('/home/claude/littlelight/index.html').read()
s=re.sub(r'<link (rel="preconnect"|href="https://fonts)[^>]*>\n','',s)
s=s.replace('<link rel="artifact-thumbnail" href="thumb.jpg">\n','')
s=s.replace('    <claude-share></claude-share>\n','').replace('claude-share{--claude-radius:999px}\n','')
s=s.replace('font:16px/1.5 Sora,"Noto Sans SC",system-ui','font:16px/1.5 "PingFang SC","OPlusSans 3.0","HarmonyOS Sans SC","MiSans","Noto Sans SC",system-ui')
import re as _re
s=_re.sub(r'light-dark\(([^,()]+(?:\([^()]*\))?),[^()]+(?:\([^()]*\))?\)',lambda m:m.group(1),s)
for a,b in [('color-mix(in srgb,var(--bg) 82%,transparent)','rgba(245,241,255,.85)'),('color-mix(in srgb,var(--card) 88%,transparent)','rgba(255,255,255,.9)'),
 ('color-mix(in srgb,var(--glow) 40%,transparent)','rgba(255,217,138,.4)'),('color-mix(in srgb,var(--v) 10%,var(--card))','#f2ebfe')]:
    assert a in s,a; s=s.replace(a,b)
s=s.replace(':root{color-scheme:light dark;',':root{color-scheme:light;')
assert 'light-dark(' not in s and 'color-mix(' not in s
assert 'googleapis' not in s and 'claude-share' not in s
open('assets/index.html','w').write(s)
