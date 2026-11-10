import fs from 'node:fs/promises';
import path from 'node:path';
import { pathToFileURL } from 'node:url';
import { Presentation, PresentationFile } from '@oai/artifact-tool';

const WS = 'C:/Users/Hp/Desktop/G-Banque';
const BUILD = path.join(WS, 'work/.codex-caution-pptx-build');
const STAGING = path.join(BUILD, 'finalizer');
const FINAL = path.join(WS, 'work/.codex-caution-pptx-final/presentation-cycle-cautions-v2.pptx');
const SKILL = 'C:/Users/Hp/.codex/plugins/cache/openai-primary-runtime/presentations/26.1030.10813/skills/presentations';
const NODE = 'C:/Program Files/WindowsApps/OpenAI.CodexPrimaryRuntime.v26-1030-493-0_26.1030.493.0_x64__3k8sg7r9htsxt/dependencies/node/bin/node.exe';
const PY = 'C:/Program Files/WindowsApps/OpenAI.CodexPrimaryRuntime.v26-1030-493-0_26.1030.493.0_x64__3k8sg7r9htsxt/dependencies/python/python.exe';
const C = { navy:'#17324D', teal:'#087E8B', gold:'#D99A22', ink:'#263849', muted:'#607589', pale:'#F4F7FB', white:'#FFFFFF', line:'#DCE5EC', lightTeal:'#EAF5F5', lightGold:'#FFF7E8', lightBlue:'#EAF2F9', purple:'#F1EDFA' };
const FONT = 'Arial';
const ppt = Presentation.create({slideSize:{width:1280,height:720}});

function shape(slide, geometry, x,y,w,h, fill='none', stroke='none', sw=0, name='') {
  return slide.shapes.add({geometry,name:name||undefined,position:{left:x,top:y,width:w,height:h},fill,line:{style:'solid',fill:stroke,width:sw}});
}
function text(slide, value,x,y,w,h,size,color=C.ink,bold=false,align='left',opts={}){
  const s=shape(slide,'textbox',x,y,w,h,'none','none',0,opts.name||'');
  s.text=value;
  s.text.style={fontSize:size,typeface:FONT,color,bold,alignment:align,verticalAlignment:opts.valign||'middle',wrap:'square',autoFit:'shrinkText',insets:opts.insets??0};
  return s;
}
function rect(slide,x,y,w,h,fill,stroke='none',sw=0,r='roundRect',name=''){
  return shape(slide,r,x,y,w,h,fill,stroke,sw,name);
}
function rule(slide,x,y,w,color=C.line,h=2){rect(slide,x,y,w,h,color,'none',0,'rect');}
function header(slide,title,section='PROCESSUS CIBLE'){
  text(slide,section.toUpperCase(),68,34,620,24,16,C.teal,true);
  text(slide,title,68,65,1144,58,40,C.navy,true);
  rule(slide,68,137,1144,C.line,2);
}
function footer(slide,n){
  text(slide,'G-BANQUE • GESTION DES CAUTIONS',68,682,720,18,14,C.muted,true);
  text(slide,String(n).padStart(2,'0'),1160,682,52,18,14,C.muted,true,'right');
}
function addBullet(slide, label, x,y,w,size=22,color=C.ink){
  rect(slide,x,y+8,8,8,C.teal,'none',0,'ellipse');
  text(slide,label,x+22,y,w-22,42,size,color,false,'left',{valign:'top'});
}
function slide(title, section){const s=ppt.slides.add();s.background.fill=C.white;header(s,title,section);footer(s,ppt.slides.items.length);return s;}
function note(s,txt){s.speakerNotes.text=txt;}

// 1 — Cover
{
 const s=ppt.slides.add(); s.background.fill=C.navy;
 rect(s,74,82,10,520,C.teal,'none',0,'rect');
 text(s,'PROCESSUS MÉTIER CIBLE',112,88,650,30,18,'#89D6D4',true);
 text(s,'Gestion et suivi\ndes cautions',110,160,800,180,62,C.white,true,'left',{valign:'top'});
 text(s,'De la demande initiale à la restitution de l’original à la banque',112,372,830,70,27,'#E5EEF4',false,'left',{valign:'top'});
 rule(s,112,493,820,'#3E5A70',2);
 text(s,'Un circuit partagé entre Marchés, Finance, Secrétariat et Coursier',112,520,920,48,22,'#D2E0E9');
 text(s,'DOCUMENT DE CADRAGE',112,628,500,24,16,'#89D6D4',true);
 note(s,'Présenter ce support comme le processus métier cible, validé étape par étape. Il décrit les responsabilités, les transferts physiques et les états proposés dans G-Banque.');
}

// 2 — Overview
{
 const s=slide('Un cycle de vie, trois temps de pilotage','VUE D’ENSEMBLE');
 const cols=[
  {x:74,n:'01',t:'Demander et autoriser',d:'Le service Marchés crée la demande. Le DT et le DAF signent le document interne ; le DAF choisit la banque.',col:C.lightBlue,tag:'Demande complète'},
  {x:462,n:'02',t:'Émettre et réceptionner',d:'G-Banque produit la demande bancaire et le courriel. Finance suit la banque ; le Coursier achemine et récupère l’original.',col:C.lightTeal,tag:'Caution reçue'},
  {x:850,n:'03',t:'Engager et restituer',d:'Marchés enregistre la caution, la remet au maître d’ouvrage, puis la clôture et organise le retour de l’original à la banque.',col:C.lightGold,tag:'Cycle terminé'},
 ];
 for(const a of cols){
  rect(s,a.x,190,350,376,a.col,'none',0,'roundRect');
  text(s,a.n,a.x+24,212,62,48,34,C.teal,true);
  text(s,a.t,a.x+24,280,300,70,28,C.navy,true,'left',{valign:'top'});
  text(s,a.d,a.x+24,365,300,133,22,C.ink,false,'left',{valign:'top'});
  rule(s,a.x+24,518,302,'#C9D8E0',2);
  text(s,a.tag,a.x+24,531,302,28,18,C.teal,true);
 }
 note(s,'Insister sur le fait qu’il s’agit d’une seule demande suivie dans G-Banque, puis liée à l’enregistrement de la caution. Les passages physiques sont suivis par les rôles qui ont accès à l’application.');
}

// 3 — Request creation and signatures
{
 const s=slide('Demande et validation interne','ÉTAPES 1 À 3');
 const stages=[
  {x:70,n:'1',t:'Service Marchés',body:'Crée la demande avec le marché, son montant, le type et le montant de caution, le bénéficiaire et la date attendue.',state:'À signer par le DT'},
  {x:464,n:'2',t:'Deux signatures',body:'Le DT signe. Marchés joint le scan. Le DAF choisit la banque, l’inscrit sur le document et signe ; Finance joint le scan signé.',state:'À signer par le DAF'},
  {x:858,n:'3',t:'Envoi à la banque',body:'G-Banque génère la demande bancaire et le courriel. Finance envoie le message par bouton ; le Secrétariat est en copie.',state:'À réceptionner par le Secrétariat'},
 ];
 for(const a of stages){
  rect(s,a.x,180,350,365,C.pale,C.line,1,'roundRect');
  rect(s,a.x+22,202,48,48,C.teal,'none',0,'ellipse');
  text(s,a.n,a.x+22,202,48,48,23,C.white,true,'center');
  text(s,a.t,a.x+22,272,306,38,25,C.navy,true);
  text(s,a.body,a.x+22,324,306,145,21,C.ink,false,'left',{valign:'top'});
  rule(s,a.x+22,482,306,'#C7D8E0',2);
  text(s,a.state,a.x+22,492,306,40,17,C.teal,true);
 }
 text(s,'Modèle bancaire : standard déjà enregistré, ou spécifique choisi et joint à la demande.',72,586,1130,38,22,C.ink,true);
 text(s,'Types : administrative • restitution d’acompte • diverses • retenue de garantie • définitive • provisoire',72,626,1130,34,18,C.muted);
 note(s,'Les modèles standards sont fournis par le service Marchés et configurés dans G-Banque. Le modèle spécifique est sélectionné et joint dès la création de la demande. Les informations de la caution bancaire qui ne sont pas encore connues seront complétées lors de la création de l’enregistrement Cautions.');
}

// 4 — Bank handoff
{
 const s=slide('Transmission physique et dépôt initial','ÉTAPE 4');
 const seq=[
  {x:78,t:'Remise au Secrétariat',d:'Finance remet physiquement la demande ; le Secrétariat confirme sa réception.',st:'À réceptionner → À déposer à la banque'},
  {x:370,t:'Remise au Coursier',d:'Le Secrétariat remet le document au Coursier pour le dépôt.',st:'Remise au Coursier'},
  {x:662,t:'Dépôt physique',d:'Le Coursier dépose la demande à la banque et confirme le dépôt.',st:'Déposée à la banque — en attente'},
  {x:954,t:'Suivi quotidien',d:'Finance relance la banque. Lorsqu’elle annonce que la caution est prête, le Coursier est prévenu pour le retrait.',st:'Prête à retirer'},
 ];
 for(let i=0;i<seq.length;i++){
  const a=seq[i];
  rect(s,a.x,220,246,294,i===3?C.lightGold:C.pale,C.line,1,'roundRect');
  text(s,String(i+1).padStart(2,'0'),a.x+18,238,58,38,24,C.teal,true);
  text(s,a.t,a.x+18,294,210,42,23,C.navy,true);
  text(s,a.d,a.x+18,350,210,106,20,C.ink,false,'left',{valign:'top'});
  text(s,a.st,a.x+18,465,210,36,15,C.teal,true);
  if(i<seq.length-1){
   const ar=shape(s,'rightArrow',a.x+253,332,32,42,C.teal,'none',0);
  }
 }
 rect(s,78,552,1122,78,C.lightTeal,'none',0,'roundRect');
 text(s,'Le Coursier n’a pas accès à G-Banque. Le Secrétariat met à jour les états à chaque remise ou confirmation.',102,567,1070,48,22,C.navy,true);
 note(s,'Le courriel à la banque est déjà parti à ce stade. Ce parcours décrit maintenant l’acheminement physique du document. Le changement vers « À déposer à la banque » se fait lorsque Finance remet le document au Secrétariat ; « Remise au Coursier » à la remise physique au Coursier.');
}

// 5 — Ready / conformity
{
 const s=slide('Réception de la caution et contrôle','ÉTAPES 5 ET 6');
 const ys=[190,283,376,469];
 const items=[
  ['Finance','Suit la banque chaque jour jusqu’à ce que la caution soit prête.','Prête à retirer'],
  ['Coursier','Récupère l’original à la banque et transmet une photo par WhatsApp aux deux services.','—'],
  ['Marchés + Finance','Vérifient la conformité aux exigences du maître d’ouvrage et donnent leur accord au Coursier.','—'],
  ['En cas de non-conformité','Finance reprend le traitement avec la banque ; après accord, le Coursier rapporte l’original.','Non conforme — action Finance'],
 ];
 for(let i=0;i<items.length;i++){
  const [owner,desc,state]=items[i];
  rect(s,82,ys[i],1100,76,i===3?C.lightGold:C.pale,'none',0,'roundRect');
  text(s,String(i+1),100,ys[i]+10,44,48,25,i===3?C.gold:C.teal,true,'center');
  text(s,owner,164,ys[i]+8,260,28,19,C.navy,true);
  text(s,desc,164,ys[i]+35,760,33,20,C.ink);
  if(state!=='—')text(s,state,932,ys[i]+17,230,44,16,i===3?'#9A6500':C.teal,true,'right');
 }
 text(s,'Après les deux accords, le Coursier rapporte l’original au Secrétariat.',84,580,1098,40,24,C.navy,true);
 note(s,'La photo circule par WhatsApp. Les deux services communiquent leur décision directement au Coursier. En cas de non-conformité, Finance coordonne la correction avec la banque.');
}

// 6 — Create caution, delivery and closure
{
 const s=slide('Enregistrer, remettre et clôturer','ÉTAPES 7 À 9');
 const cols=[
  {x:76,n:'7',t:'Créer l’enregistrement',body:'Après réception et contrôle, Marchés clique « Créer la caution ». G-Banque reprend les données ; Marchés complète le numéro, la date de prise, le taux et la désignation.',st:'Commissions et TVA suivies dans le module'},
  {x:464,n:'8',t:'Remettre au maître d’ouvrage',body:'Marchés remet l’original et consigne la remise. La caution reste active pendant l’engagement.',st:'État : Caution remise au maître d’ouvrage'},
  {x:852,n:'9',t:'Clôturer et restituer',body:'Marchés récupère l’original du maître d’ouvrage, clôture la caution avec la date de mainlevée. Le Secrétariat remet l’original au Coursier pour dépôt à la banque.',st:'Fin : Coursier confirme le dépôt'},
 ];
 for(const a of cols){
  rect(s,a.x,188,352,382,C.pale,C.line,1,'roundRect');
  text(s,a.n,a.x+22,208,56,52,31,C.teal,true);
  text(s,a.t,a.x+22,275,306,70,24,C.navy,true,'left',{valign:'top'});
  text(s,a.body,a.x+22,355,306,144,20,C.ink,false,'left',{valign:'top'});
  rule(s,a.x+22,515,306,'#C7D8E0',2);
  text(s,a.st,a.x+22,523,306,42,16,C.teal,true);
 }
 text(s,'Droits cibles : Marchés crée, modifie et clôture sans supprimer • Finance consulte uniquement le module Cautions',78,600,1120,50,20,C.navy,true);
 note(s,'La création à un clic depuis la demande est la cible. Les champs connus sont préremplis ; les informations de l’acte effectivement émis par la banque sont complétées au moment de créer la caution. Les changements de type de caution sont réservés à une version ultérieure.');
}

// 7 — Statuses
{
 const s=slide('États à suivre dans G-Banque','CYCLE D’ÉTATS');
 const groups=[
  {x:72,t:'Demande et banque',col:C.lightBlue,items:['À signer par le DT','À signer par le DAF','À réceptionner par le Secrétariat','À déposer à la banque','Remise au Coursier','Déposée à la banque — en attente de la caution']},
  {x:464,t:'Réception et traitement',col:C.lightTeal,items:['Prête à retirer','Non conforme — action Finance','Caution réceptionnée par le Secrétariat','Caution enregistrée','Caution remise au maître d’ouvrage']},
  {x:856,t:'Engagement et fin',col:C.lightGold,items:['Active (module Cautions)','À restituer à la banque','Restituée à la banque']},
 ];
 for(const g of groups){
  rect(s,g.x,180,350,440,g.col,'none',0,'roundRect');
  text(s,g.t,g.x+20,198,310,42,23,C.navy,true);
  let y=254;
  for(const it of g.items){
   rect(s,g.x+20,y+7,7,7,C.teal,'none',0,'ellipse');
   text(s,it,g.x+40,y,286,52,20,C.ink,false,'left',{valign:'top'});y+=57;
  }
 }
 text(s,'État final : « Restituée à la banque » après confirmation du Coursier ; le cycle s’arrête à ce point.',74,632,1120,36,21,C.navy,true);
 note(s,'Distinguer les états du processus de demande du statut de la caution dans le module Cautions (Active/Clôturée). Le statut « Non conforme — action Finance » est une branche de traitement qui retourne vers la banque.');
}

// 8 — Ownership and implementation impact
{
 const s=slide('Responsabilités et évolutions à formaliser','DÉCISION DE MISE EN ŒUVRE');
 const rows=[
  ['SERVICE MARCHÉS','Créer les demandes ; obtenir les signatures ; contrôler ; créer/modifier/clôturer la caution ; remettre et récupérer l’original.'],
  ['SERVICE FINANCE','DAF choisit la banque et signe ; envoi courriel ; suivi bancaire quotidien ; traitement des non-conformités ; lecture du module Cautions.'],
  ['SECRÉTARIAT','Réceptionner, transmettre les originaux et coordonner les déplacements du Coursier ; actualiser les états de passage.'],
  ['COURSIER','Acheminer, déposer et récupérer les originaux ; confirmer les mouvements au Secrétariat ; aucun accès à G-Banque.'],
 ];
 let y=172;
 for(let i=0;i<rows.length;i++){
  rect(s,78,y,1122,73,i%2?C.white:C.pale,C.line,1,'roundRect');
  text(s,rows[i][0],96,y+11,245,50,18,C.teal,true);
  text(s,rows[i][1],356,y+9,822,56,18,C.ink,false,'left',{valign:'top'});
  y+=82;
 }
 rule(s,78,510,1122,C.line,2);
 text(s,'Évolutions nécessaires dans G-Banque',82,526,1100,34,23,C.navy,true);
 addBullet(s,'Créer et suivre la demande, ses documents et ses états.',92,568,520,19);
 addBullet(s,'Générer la demande bancaire et le courriel avec bouton d’envoi.',650,568,540,19);
 addBullet(s,'Créer la caution depuis la demande et appliquer les droits cibles.',92,618,520,19);
 addBullet(s,'Module Cautions : Marchés gère ; Finance consulte ; suppression interdite.',650,618,540,19);
 note(s,'Le processus décrit est une cible et ne suppose pas que toutes ces fonctions existent déjà. La documentation actuelle de G-Banque réserve encore la création, la modification et la clôture du module Cautions à Finance.');
}

await fs.mkdir(BUILD,{recursive:true});
for(let i=0;i<ppt.slides.items.length;i++){
  const blob=await ppt.export({slide:ppt.slides.items[i],format:'png',scale:1});
  await fs.writeFile(path.join(BUILD,`slide-${String(i+1).padStart(2,'0')}.png`),new Uint8Array(await blob.arrayBuffer()));
}
const montage=await ppt.export({format:'webp',montage:true});
await fs.writeFile(path.join(BUILD,'montage.webp'),new Uint8Array(await montage.arrayBuffer()));
const candidate=path.join(BUILD,'candidate.pptx');
await (await PresentationFile.exportPptx(ppt)).save(candidate);
await fs.mkdir(STAGING,{recursive:true});
await fs.mkdir(path.dirname(FINAL),{recursive:true});
const {finalizePresentation}=await import(pathToFileURL(path.join(SKILL,'container_tools/artifact_tool_utils.mjs')).href);
const report=await finalizePresentation({
  explicitTotalSlideCount:8,
  requiredNativeTableOwnerSlides:[],
  requiredNativeChartOwnerSlides:[],
  workspaceDir:WS,
  candidatePath:candidate,
  finalPath:FINAL,
  pythonExecutable:PY,
  integrityValidatorPath:path.join(SKILL,'container_tools/inspect_presentation_package_integrity.py'),
  layoutValidatorPath:path.join(SKILL,'container_tools/inspect_presentation_layout_geometry.py'),
  layoutArgs:['--expected-slide-size-emu','12192000,6858000','--validate-bullet-geometry','--validate-heading-fit'],
  fontPolicy:{basis:'design',families:[FONT]},
  verifyArtifactToolImport:true,
  receiptPath:path.join(STAGING,'presentation-cycle-cautions-v2.validation.json'),
});
console.log(JSON.stringify({slides:ppt.slides.items.length,final:FINAL,report},null,2));
