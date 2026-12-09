"""Build an explicitly finite Kotlin snapshot from a KLIE final Python export."""
import argparse, collections, itertools, json, pathlib, sys
ap=argparse.ArgumentParser()
ap.add_argument("engine_dir", type=pathlib.Path)
ap.add_argument("output", type=pathlib.Path)
args=ap.parse_args()
sys.path.insert(0,str(args.engine_dir.resolve()))
from manual_chat import Engine, DIRECTION
from klie_final import install
from klie_manual_fallback import FAILURE, DISCLAIMER
import productive as p
import integrated as I
from base import norm
e=install(Engine())
output=args.output
output.mkdir(parents=True,exist_ok=True)
expected=json.loads((args.engine_dir/'expected.json').read_text())
review,lexical={},{}
for direction, d in DIRECTION.items():
    a,b=('english','karbi') if direction=='en-karbi' else ('karbi','english')
    groups=collections.defaultdict(list)
    for row in e.model.records: groups[p.kkey(row[a])].append(row)
    review[direction]={}
    for k, rows in groups.items():
        vals={p.kkey(r[b]):r[b] for r in rows}
        review[direction][k] = ({'status':'historical_or_local_review_recall','text':next(iter(vals.values()))}
                                if len(vals)==1 else {'status':'conflicting_records'})
    table=e.model.data['lex']['directions'][d]
    lexical[direction]={}
    blocked=set(table['blocked'])
    for k,rows in table['entries'].items():
        vals={r['target_text'] for r in rows}
        if k not in blocked and len(vals)==1:
            lexical[direction][k]={'status':'workbook_lexical_match','text':next(iter(vals))}
# Enumerate declared bounded clause shapes, actual workbook sentences,
# and all compound/subordinate variants supported by the final wrappers.
inputs=set(expected)
def add(s, ends=('', '.')):
    inputs.update(norm(s).rstrip('.!?')+end for end in ends)
for row in e.model.data['sentences']:
    if row.get('english','').strip():
        inputs.add(norm(row['english']))
for row in e.model.records:
    inputs.add(norm(row['english']))
g=p.Grammar(e.model.records,e.model.data['lex']['directions']['en-mjw'],p.development())
arguments=collections.defaultdict(lambda:{''})
for verb, words in p.CLASSES.items():
    for word in words:
        for article in ('','a ','an ','the '):
            arguments[verb].add(('to ' if verb=='go' and not (word=='home' and not article) else '')+article+word)
for v,m,a in g.direct: arguments[v].add(a)
for v in I.V:
    for s,m,a,t in itertools.product(I.SUB,p.MODES,arguments[v],('','yesterday','tomorrow')):
        if t=='yesterday' and m not in ('past','pastprog') or t=='tomorrow' and m!='future':continue
        add(I.english((s,v,m,a,t)))
        # The English parser also accepts repeated periods; handle ordinary punctuation variants.
for s in I.SUB:
    be='am' if s=='i' else 'is' if s in ('he','she') else 'are'
    have='has' if s in ('he','she') else 'have'
    do='does' if s in ('he','she') else 'do'
    for obj in ('',' rice',' an apple'):
        for q in (f'{be} {s} eating{obj}', f'did {s} eat{obj}',f'{have} {s} eaten{obj}'):
            add(q, ('','?'))
    for q in (f'where {do} {s} live',f'when did {s} come'):
        add(q, ('','?'))
for noun,art in itertools.product(('market','village','garden','river'),('','the ')):
    add('where is '+art+noun,('','?'))
for polite, place in itertools.product(('','please '),('home','house')):
    add(polite+'come to my '+place, ('','.','!'))
past=collections.defaultdict(set)
for row in e.model.records:
    main=p.kkey(row['english'])
    f=p.parse(main)
    if not f:continue
    s,v,m,a,t=f
    if m=='past' and not t and s!='we':past[s].add(main)
    clause='when i was going home' if m=='pastprog' and s in ('he','she','you','they') else 'if he comes' if m=='future' and s=='i' else None
    if clause:
        for form in (clause+', '+main,main+' '+clause,main+', '+clause):add(form)
for s, clauses in past.items():
    for a,b in itertools.product(clauses,repeat=2):
        add(a+' and '+b); add(a+' and '+b.split(' ',1)[1])
fallback={}
for sentence in sorted(inputs):
    if not sentence.strip():continue
    r=e.translate(sentence)
    if r.can_use_last_option:
        r=e.chat.use_last_option(r.request_id)
        if r.status=='experimental_unverified':
            fallback[norm(sentence)]={'text':r.translations[0]['text'],'trace':list(r.explanation)}
    # Avoid retaining generated request history.
    e.chat._requests.clear(); e.chat._attempts.clear()
asset={'schema':1,'source':'KLIE V7 final Python export','failure':FAILURE,'disclaimer':DISCLAIMER,
       'review':review,'lexical':lexical,'fallback':fallback}
(out:=output/'klie_runtime.json').write_text(json.dumps(asset,ensure_ascii=False,separators=(',',':')),encoding='utf-8')
(output/'klie_expected.json').write_text(json.dumps(expected,ensure_ascii=False,indent=2),encoding='utf-8')
print('Reviewed keys:',{k:len(v) for k,v in review.items()})
print('Lexical keys:',{k:len(v) for k,v in lexical.items()})
print('Probed English inputs:',len(inputs),'Experimental supported keys:',len(fallback))
print('Size:',out.stat().st_size)
e.close()
