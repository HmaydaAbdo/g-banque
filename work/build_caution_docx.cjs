const {
  Document, Packer, Paragraph, TextRun, HeadingLevel, AlignmentType,
  ImageRun, PageBreak, Header, Footer, Table, TableRow, TableCell,
  WidthType, BorderStyle, ShadingType, LevelFormat
} = require('docx');
const fs = require('fs');
const path = require('path');
const out = 'C:\\Users\\Hp\\Documents\\Codex\\2026-11-04\\je-v\\outputs';
const navy='17324D', teal='087E8B', gray='607589', pale='EAF3F7', gold='D99A22';
const p=(text,opts={})=>new Paragraph({spacing:{after:opts.after??130,line:opts.line??280},...opts.paragraph,children:[new TextRun({text,bold:!!opts.bold,color:opts.color||'263849',size:opts.size||21,font:'Aptos'})]});
const rich=(runs,opts={})=>new Paragraph({spacing:{after:opts.after??130,line:280},...opts.paragraph,children:runs.map(r=>new TextRun({font:'Aptos',size:opts.size||21,color:'263849',...r}))});
const h=(text,level=HeadingLevel.HEADING_1)=>new Paragraph({heading:level,spacing:{before:level===HeadingLevel.HEADING_1?260:160,after:110},children:[new TextRun({text,bold:true,color:navy,font:'Aptos'})]});
const bullet=(text)=>new Paragraph({bullet:{indent:360},hanging:180,spacing:{after:65,line:260},children:[new TextRun({text,font:'Aptos',size:20,color:'263849'})]});
const cell=(txt,fill='FFFFFF',bold=false,color='263849')=>new TableCell({width:{size:4680,type:WidthType.DXA},shading:{fill,type:ShadingType.CLEAR},margins:{top:95,bottom:95,left:140,right:140},children:[new Paragraph({spacing:{after:0,line:250},children:[new TextRun({text:txt,font:'Aptos',size:19,bold,color})]})]});
const row=(a,b,fill='FFFFFF')=>new TableRow({children:[cell(a,fill,true,navy),cell(b,fill)]});
const table=(rows)=>new Table({width:{size:9360,type:WidthType.DXA},columnWidths:[4680,4680],rows,borders:{insideH:{style:BorderStyle.SINGLE,size:3,color:'DCE5EC'},insideV:{style:BorderStyle.SINGLE,size:3,color:'DCE5EC'},top:{style:BorderStyle.SINGLE,size:3,color:'DCE5EC'},bottom:{style:BorderStyle.SINGLE,size:3,color:'DCE5EC'},left:{style:BorderStyle.SINGLE,size:3,color:'DCE5EC'},right:{style:BorderStyle.SINGLE,size:3,color:'DCE5EC'}}});

const children=[];
children.push(new Paragraph({alignment:AlignmentType.CENTER,spacing:{before:700,after:100},children:[new TextRun({text:'PROCESSUS DE GESTION DES CAUTIONS',font:'Aptos Display',bold:true,color:navy,size:34})]}));
children.push(new Paragraph({alignment:AlignmentType.CENTER,spacing:{after:300},children:[new TextRun({text:'Demande et validation interne • Étapes 1 et 2',font:'Aptos',color:teal,size:25,bold:true})]}));
children.push(new Paragraph({border:{bottom:{style:BorderStyle.SINGLE,size:12,color:teal,space:1}},spacing:{after:280},children:[new TextRun({text:'DOCUMENT DE TRAVAIL — PROCESSUS CIBLE',font:'Aptos',bold:true,color:gray,size:16})]}));
children.push(h('Contexte et objectif'));
children.push(p('La préparation d’une caution mobilise le service Marchés, la Direction technique, la Finance et la Direction financière. Ce document formalise les deux premières étapes du circuit, depuis la demande créée par le service Marchés jusqu’à sa validation par le DAF et son enregistrement complet dans G-Banque.'));
children.push(rich([{text:'Périmètre : ',bold:true,color:teal},{text:'suivi des cautions uniquement. Les pièces générales du dossier d’appel d’offres ne sont pas suivies dans ce processus. Les documents imprimés, signés et scannés sont ceux nécessaires à la demande de caution.'}]));
children.push(rich([{text:'Principe de fonctionnement : ',bold:true,color:teal},{text:'G-Banque centralise la demande, son état d’avancement, la banque retenue et le document portant les signatures requises. Le circuit ci-dessous est la cible à formaliser.'}]));
children.push(h('Vue d’ensemble'));
children.push(table([
 row('1 — HANANE / Marchés','Crée une demande complète et fait signer la section du Directeur technique.','EAF3FB'),
 row('2 — AFAF / Finance et DAF','AFAF présente le document au DAF ; le DAF choisit la banque et signe. AFAF finalise la demande dans G-Banque.','E8F6F3'),
]));
children.push(h('Étape 1 — Créer et faire signer la demande'));
children.push(rich([{text:'Responsable : ',bold:true,color:teal},{text:'HANANE — Service Marchés.'}]));
children.push(p('HANANE crée la demande dans G-Banque. Tous les renseignements obligatoires doivent être complétés avant l’envoi à Finance.'));
children.push(bullet('Contexte : appel d’offres (AO) ou marché acquis.'));
children.push(bullet('Référence : référence de l’AO, ou numéro et nom du marché acquis.'));
children.push(bullet('Montant de référence : montant de l’AO ou montant du marché, selon le contexte sélectionné.'));
children.push(bullet('Caution demandée : type, montant, maître d’ouvrage ou bénéficiaire, et date prévue de remise au service Marchés.'));
children.push(bullet('Modèle attendu : standard ou spécifique. Si spécifique, HANANE joint l’exemple souhaité.'));
children.push(p('Une fois les champs renseignés, G-Banque génère un document de demande comportant deux sections de signature : l’une pour le Directeur technique et l’autre pour le DAF. HANANE imprime ce document et le soumet au Directeur technique, qui signe sa section. Elle scanne ensuite la version signée et la joint à la demande dans G-Banque.',{after:140}));
children.push(rich([{text:'Condition d’envoi à Finance : ',bold:true,color:teal},{text:'tous les champs sont renseignés ; l’exemple est joint si le modèle spécifique est choisi ; le document généré, signé par le Directeur technique, est scanné et joint à la demande. Tant que ces conditions ne sont pas réunies, la demande ne peut pas être soumise.'}]));
children.push(rich([{text:'Résultat : ',bold:true,color:teal},{text:'AFAF voit dans G-Banque la demande complète et le document déjà signé par le Directeur technique.'}]));

children.push(new Paragraph({children:[new PageBreak()]}));
children.push(h('Étape 2 — Choisir la banque et compléter la validation'));
children.push(rich([{text:'Responsable du traitement : ',bold:true,color:teal},{text:'AFAF — Finance. Décision bancaire : DAF.'}]));
children.push(p('AFAF ouvre dans G-Banque la demande et le document signé par le Directeur technique. Elle imprime ce document et le remet au DAF pour décision.'));
children.push(table([
 row('AFAF — Finance','Consulte la demande et le scan DT dans G-Banque ; imprime le document déjà signé par le Directeur technique ; le transmet au DAF.','E8F6F3'),
 row('DAF','Choisit la banque ; inscrit la banque retenue dans la section prévue du document ; signe sa section.','F1EDFA'),
 row('AFAF — Finance','Récupère le document signé par le DAF ; le scanne ; renseigne dans G-Banque la banque choisie ; joint le scan comportant les deux signatures ; marque la demande « Traitée ».','E8F6F3'),
]));
children.push(h('Résultat attendu'));
children.push(p('La demande est marquée « Traitée » dans G-Banque. La banque retenue est renseignée et le document scanné portant les signatures du Directeur technique et du DAF est joint à la demande.'));
children.push(rich([{text:'Intervenants des étapes suivantes : ',bold:true,color:teal},{text:'ASMAE — Réception — coordonnera les échanges avec le coursier ; AZIZ — Coursier — interviendra pour les déplacements nécessaires vers la banque. Leur circuit sera précisé dans l’étape suivante.'}]));
children.push(h('Schéma du processus — vue à couloirs'));
children.push(p('Suivez les flèches : elles montrent le passage de la demande ou du document entre les rôles. La branche « incomplet » bloque la transmission à Finance jusqu’à régularisation.',{size:19}));
children.push(new Paragraph({alignment:AlignmentType.CENTER,spacing:{before:150,after:80},children:[new ImageRun({data:fs.readFileSync(path.join(out,'schema-circuit-demande-caution.png')),type:'png',transformation:{width:690,height:429}})]}));
children.push(p('Document à valider par les équipes • Prochaine étape : remise de la caution à la banque et coordination Réception / Coursier.',{size:16,color:gray,paragraph:{alignment:AlignmentType.CENTER}}));

const doc=new Document({
  styles:{default:{document:{run:{font:'Aptos',size:21,color:'263849'},paragraph:{spacing:{after:120,line:280}}},heading1:{run:{font:'Aptos Display',size:27,bold:true,color:navy},paragraph:{spacing:{before:220,after:100}}},heading2:{run:{font:'Aptos Display',size:23,bold:true,color:teal}}}},
  sections:[{properties:{page:{size:{width:15840,height:12240,orientation:'landscape'},margin:{top:680,right:920,bottom:680,left:920}}},headers:{default:new Header({children:[new Paragraph({alignment:AlignmentType.RIGHT,children:[new TextRun({text:'STAPORT • CIRCUIT CAUTIONS',font:'Aptos',size:15,color:gray,bold:true})]})]})},footers:{default:new Footer({children:[new Paragraph({alignment:AlignmentType.CENTER,children:[new TextRun({text:'Processus cible — Étapes 1 et 2',font:'Aptos',size:14,color:gray})]})]})},children}]
});
Packer.toBuffer(doc).then(buf=>fs.writeFileSync(path.join(out,'processus-demande-caution-etapes-1-2.docx'),buf));
