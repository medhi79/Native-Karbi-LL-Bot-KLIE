"""Independent check of the packaged data and Kotlin routing contract (not a Kotlin compilation)."""
import gzip, json, pathlib, re, unicodedata
base=pathlib.Path(__file__).resolve().parents[2]/'app/src/main/assets'
data=json.loads(gzip.decompress((base/'klie_runtime.json.gz').read_bytes()))
expected=json.loads((pathlib.Path(__file__).parent/'klie_expected.json').read_text())
def norm(s):return ' '.join(unicodedata.normalize('NFC',s).casefold().split())
def lookup(s,d):
    return data['review'][d].get(norm(s).rstrip('.').strip()) or data['lexical'][d].get(norm(s))
def default(s,d):
    r=lookup(s,d)
    if r is None and d=='en-karbi' and re.match(r'^(where|what|when|who|why|how|which|am|is|are|do|does|did|have|has|will|can|could|would|should) ',norm(s)) and re.search(r'[\w)]$',s.strip()):
        r=lookup(s.strip()+'?',d)
    return [r['text'],'DEFAULT',r['status'],None,False] if r and 'text' in r else [data['failure'],'DEFAULT','insufficient_data',None,False]
def retry(s,d):
    assert default(s,d)[2]=='insufficient_data'
    r=data['fallback'].get(norm(s)) if d=='en-karbi' else None
    if not r:return [data['failure'],'LAST_OPTION','insufficient_data',None,False]
    assert r['text'].strip() and r['trace'] and all(t for t in r['trace'])
    return [r['text'],'LAST_OPTION','experimental_unverified',data['disclaimer'],True]
for s,want in expected.items():
    initial=default(s,'en-karbi')
    assert initial[1]=='DEFAULT' and initial[3] is None and not initial[4]
    got=retry(s,'en-karbi') if initial[2]=='insufficient_data' else initial
    assert got==want,(s,got,want)
for s in data['fallback']:
    assert default(s,'en-karbi')[2]=='insufficient_data',s
    assert retry(s,'en-karbi')[2]=='experimental_unverified'
assert default('Water','en-karbi')[0]=='Lang'
assert default('Ne school dam bom','karbi-en')[0]=='I am going to school.'
assert default('Lang','karbi-en')[2]=='insufficient_data'
assert retry('zzzz nonexistent example 8627','en-karbi')[0]==data['failure']
assert retry('zzzz nonexistent example 8627','karbi-en')[0]==data['failure']
print(f'{len(expected)} exported regression cases passed; {len(data["fallback"])} draft entries passed trace and default-failure checks.')
