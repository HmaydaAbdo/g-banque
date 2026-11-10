from PIL import Image, ImageDraw, ImageFont
from pathlib import Path

OUT = Path(r"C:\Users\Hp\Documents\Codex\2026-11-04\je-v\outputs")
OUT.mkdir(parents=True, exist_ok=True)
W, H = 1800, 1120
im = Image.new("RGB", (W, H), "#f4f7fb")
d = ImageDraw.Draw(im)
fontpath = r"C:\Windows\Fonts\segoeui.ttf"
boldpath = r"C:\Windows\Fonts\segoeuib.ttf"
def f(sz, bold=False):
    try: return ImageFont.truetype(boldpath if bold else fontpath, sz)
    except: return ImageFont.load_default()

navy, teal, gold, pale, ink = "#17324D", "#087E8B", "#D99A22", "#EAF3F7", "#263849"
d.rounded_rectangle((24, 24, W-24, H-24), radius=28, fill="white", outline="#d9e2ec", width=3)
d.text((70, 54), "CIRCUIT DE LA DEMANDE DE CAUTION", font=f(38, True), fill=navy)
d.text((72, 108), "Deux étapes validées • circuit cible dans G-Banque", font=f(22), fill="#607589")

lanes = [
    ("MARCHÉS", "HANANE", "#e9f2fb"),
    ("G-BANQUE", "Système", "#f2f6f9"),
    ("DIRECTION TECHNIQUE", "Directeur technique", "#fff8e8"),
    ("FINANCE", "AFAF", "#e8f6f3"),
    ("DIRECTION FINANCIÈRE", "DAF", "#f1edfa"),
]
left, top, labelw, rowh = 52, 178, 270, 166
for i,(a,b,c) in enumerate(lanes):
    y=top+i*rowh
    d.rounded_rectangle((left,y,left+labelw-10,y+rowh-10),radius=16,fill=c)
    d.text((left+20,y+42),a,font=f(18,True),fill=navy)
    d.text((left+20,y+75),b,font=f(17),fill="#52677a")
    d.rectangle((left+labelw+12,y+rowh-3,W-62,y+rowh),fill="#e4ebf1")

def box(x,y,w,h,title,body,color=navy):
    d.rounded_rectangle((x,y,x+w,y+h),radius=17,fill="white",outline=color,width=3)
    d.text((x+18,y+14),title,font=f(19,True),fill=color)
    lines=body.split("|")
    yy=y+48
    for line in lines:
        d.text((x+18,yy),line,font=f(16),fill=ink); yy+=24
def arrow(x1,y1,x2,y2,color=teal):
    d.line((x1,y1,x2,y2),fill=color,width=5)
    import math
    a=math.atan2(y2-y1,x2-x1); l=15
    p1=(x2-l*math.cos(a-0.5),y2-l*math.sin(a-0.5)); p2=(x2-l*math.cos(a+0.5),y2-l*math.sin(a+0.5))
    d.polygon([(x2,y2),p1,p2],fill=color)

# stage one: request, completeness gate, DT signing
box(365,194,345,125,"1 • Créer la demande","Contexte AO ou marché acquis|Référence et montant correspondant|Type, montant, bénéficiaire, échéance|Modèle standard ou spécifique (+ exemple)")
box(755,194,295,125,"Contrôle obligatoire","Tous les champs sont remplis|Exemple joint si modèle spécifique|Document de demande généré")
box(1095,360,300,120,"Signature DT","Imprimer le document|Le Directeur technique signe sa section")
box(1430,194,300,125,"Retour dans G-Banque","Scanner le document signé DT|Joindre le scan à la demande|Soumettre à Finance uniquement complet")
arrow(710,255,755,255); arrow(1050,255,1095,405); arrow(1395,405,1430,255)
d.text((800,324),"Si incomplet : compléter avant envoi",font=f(15,True),fill="#9c5b00")

# stage two
box(365,360,345,120,"2 • AFAF reçoit","Demande complète visible|Document signé par le DT disponible")
box(755,526,300,120,"Préparer le passage DAF","AFAF imprime le document déjà signé|Le transmet au DAF pour décision")
box(1095,526,300,120,"Décision du DAF","Choisit la banque|Inscrit la banque sur le document|Signe sa section")
box(1430,692,300,128,"Finaliser dans G-Banque","AFAF indique la banque choisie|Joint le scan avec les 2 signatures|Marque la demande « Traitée »")
arrow(710,420,755,586); arrow(1055,586,1095,586); arrow(1395,586,1430,748)
d.text((520,806),"Sortie des étapes 1–2 : demande complète, signée DT + DAF, banque choisie et enregistrée.",font=f(21,True),fill=navy)
d.rounded_rectangle((365,858,1730,950),radius=16,fill="#fff8e8",outline="#edd59d",width=2)
d.text((392,879),"À définir à l’étape suivante : remise à la banque et rôle d’ASMAE (Réception) / AZIZ (Coursier).",font=f(20),fill="#73520f")
d.text((365,982),"Légende : flèches = passage de la demande ou du document • Les écrans décrits représentent le processus cible.",font=f(16),fill="#607589")
im.save(OUT/"schema-circuit-demande-caution.png",dpi=(160,160))

# HTML animation with responsive SVG lane map and animated token
html = r'''<!doctype html><html lang="fr"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Animation — circuit de demande de caution</title><style>
:root{--navy:#17324d;--teal:#087e8b;--gold:#d99a22;--paper:#f4f7fb;--ink:#263849}*{box-sizing:border-box}body{margin:0;background:var(--paper);font:16px/1.45 "Segoe UI",Arial,sans-serif;color:var(--ink)}main{max-width:1500px;margin:28px auto;padding:28px;background:#fff;border-radius:20px;box-shadow:0 10px 40px #17324d16}h1{margin:0;color:var(--navy);font-size:clamp(24px,3vw,38px)}.sub{color:#62788a;margin:6px 0 18px}.controls{display:flex;gap:10px;align-items:center;flex-wrap:wrap;margin:12px 0 18px}button{border:0;border-radius:9px;background:var(--navy);color:white;padding:10px 16px;font-weight:650;cursor:pointer}button.secondary{background:#e9f0f5;color:var(--navy)}.label{font-weight:700;color:var(--teal);margin-left:8px}svg{width:100%;height:auto;display:block;background:#f8fafc;border-radius:14px}.lane{stroke:#d8e2eb;stroke-width:1}.lane-label{font-weight:700;font-size:17px;fill:var(--navy)}.node{fill:white;stroke:#52718d;stroke-width:2.5;rx:14}.active .node{stroke:var(--gold);stroke-width:5;filter:drop-shadow(0 3px 5px #d99a2244)}.title{font-weight:700;font-size:16px;fill:var(--navy)}.body{font-size:13px;fill:#3c5266}.flow{fill:none;stroke:#b9c9d7;stroke-width:4;marker-end:url(#arr)}.flow.lit{stroke:var(--teal);stroke-width:6}.token{fill:var(--gold);stroke:#fff;stroke-width:4;filter:drop-shadow(0 2px 3px #172b3a55);transition:cx .85s ease,cy .85s ease}.legend{font-size:14px;color:#61778a}.note{padding:12px 16px;background:#fff8e8;border-left:4px solid var(--gold);border-radius:8px;margin-top:16px}.print{background:#eef5f8}
</style></head><body><main><h1>Circuit de la demande de caution</h1><div class="sub">Animation du processus cible — étapes 1 et 2 • sélectionnez une étape ou lancez la lecture</div><div class="controls"><button id="play">▶ Lire le parcours</button><button class="secondary" id="prev">← Précédent</button><button class="secondary" id="next">Suivant →</button><span class="label" id="stepLabel">Étape 1 — Création par HANANE</span></div>
<svg viewBox="0 0 1500 770" role="img" aria-label="Schéma à couloirs du processus de demande et signature de caution"><defs><marker id="arr" markerWidth="10" markerHeight="10" refX="8" refY="5" orient="auto"><path d="M0,0 L10,5 L0,10 z" fill="#087e8b"/></marker></defs>
<g id="lanes"></g><g id="flows"></g><g id="nodes"></g><circle class="token" id="token" r="13" cx="0" cy="0" style="opacity:0"/></svg>
<p class="legend">HANANE : Marchés • Directeur technique : signe la première section • AFAF : Finance • DAF : choisit la banque et signe la seconde section.</p><div class="note"><b>Condition d’envoi :</b> demande complète, modèle spécifique accompagné de son exemple si nécessaire, document généré, signé par le Directeur technique, scanné et joint dans G-Banque. Après signature du DAF, AFAF indique la banque, joint le scan portant les deux signatures et marque la demande « Traitée ».</div><div class="note print"><b>Étape suivante à formaliser :</b> acheminement de la demande vers la banque avec ASMAE (Réception) et AZIZ (Coursier).</div></main><script>
const laneNames=['MARCHÉS — HANANE','G-BANQUE','DIRECTION TECHNIQUE','FINANCE — AFAF','DIRECTION FINANCIÈRE — DAF'];const nodes=[
{x:300,y:30,l:0,t:'Créer la demande',b:'AO ou marché acquis • référence et montant associés|Type / montant caution • bénéficiaire • date de remise|Modèle standard ou spécifique (+ exemple si spécifique)'},
{x:570,y:30,l:1,t:'Contrôle et document',b:'Vérification des champs obligatoires|Génération du document à deux sections de signature'},
{x:830,y:30,l:2,t:'Signature du DT',b:'HANANE imprime et soumet le document|Le Directeur technique signe sa section'},
{x:1090,y:30,l:1,t:'Joindre et transmettre',b:'Scanner la version signée par le DT|Joindre à G-Banque puis soumettre à Finance'},
{x:300,y:470,l:3,t:'AFAF reçoit la demande',b:'Demande complète et document signé visibles|AFAF imprime le document signé DT'},
{x:570,y:470,l:4,t:'Décision du DAF',b:'AFAF remet le document au DAF|Le DAF choisit la banque, la note et signe'},
{x:850,y:470,l:3,t:'Finaliser dans G-Banque',b:'AFAF indique la banque retenue|Joint le scan portant les 2 signatures|Marque la demande « Traitée »'}];
const xs=[300,570,830,1090,300,570,850], ys=nodes.map(n=>[60,205,350,205,500,645,500][nodes.indexOf(n)]);const centers=[];
const lg=document.querySelector('#lanes'),ng=document.querySelector('#nodes'),fg=document.querySelector('#flows');laneNames.forEach((n,i)=>{let y=i*150;lg.insertAdjacentHTML('beforeend',`<rect class="lane" x="10" y="${y}" width="1480" height="148" rx="12" fill="${['#e9f2fb','#f2f6f9','#fff8e8','#e8f6f3','#f1edfa'][i]}"/><text class="lane-label" x="28" y="${y+28}">${n}</text>`)});
nodes.forEach((n,i)=>{let x=xs[i],y=ys[i];centers.push([x+170,y+55]);let [a,b]=[n.b.split('|').slice(0,2).join('|'),n.b.split('|').slice(2).join('|')];ng.insertAdjacentHTML('beforeend',`<g id="n${i}"><rect class="node" x="${x}" y="${y}" width="235" height="110"/><text class="title" x="${x+13}" y="${y+24}">${n.t}</text>${n.b.split('|').map((s,j)=>`<text class="body" x="${x+13}" y="${y+48+j*18}">${s}</text>`).join('')}</g>`)});
const seq=[[0,1],[1,2],[2,3],[3,4],[4,5],[5,6]];seq.forEach(([a,b])=>fg.insertAdjacentHTML('beforeend',`<path class="flow" id="f${a}" d="M${centers[a][0]},${centers[a][1]} C${(centers[a][0]+centers[b][0])/2},${centers[a][1]} ${(centers[a][0]+centers[b][0])/2},${centers[b][1]} ${centers[b][0]},${centers[b][1]}"/>`));
let i=0,timer;const labels=['Étape 1 — HANANE crée la demande','Contrôle de complétude et génération du document','Le Directeur technique signe sa section','Demande complète transmise à AFAF','Étape 2 — AFAF remet le document au DAF','Le DAF choisit la banque et signe','AFAF joint le scan doublement signé et marque « Traitée »'];function setStep(v){i=(v+nodes.length)%nodes.length;document.querySelectorAll('#nodes g').forEach((g,k)=>g.classList.toggle('active',k===i));document.querySelectorAll('.flow').forEach((p,k)=>p.classList.toggle('lit',k<i));document.querySelector('#stepLabel').textContent=labels[i];const c=document.querySelector('#token');c.style.opacity=1;c.setAttribute('cx',centers[i][0]);c.setAttribute('cy',centers[i][1]-42)}function stop(){clearInterval(timer);timer=null;document.querySelector('#play').textContent='▶ Lire le parcours'}document.querySelector('#next').onclick=()=>{stop();setStep(i+1)};document.querySelector('#prev').onclick=()=>{stop();setStep(i-1)};document.querySelector('#play').onclick=()=>{if(timer){stop();return}document.querySelector('#play').textContent='Ⅱ Pause';timer=setInterval(()=>{if(i===nodes.length-1){stop();return}setStep(i+1)},1900)};setStep(0);
</script></body></html>'''
(OUT/"animation-circuit-caution.html").write_text(html, encoding="utf-8")

