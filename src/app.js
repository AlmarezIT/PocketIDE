import {EditorView,keymap,lineNumbers,highlightActiveLine,highlightActiveLineGutter,drawSelection,placeholder,Decoration,WidgetType} from '@codemirror/view';
import {EditorState,StateField,Prec} from '@codemirror/state';
import {sug} from './sug.mjs';
import {SN,expand} from './snip.mjs';
import {defaultKeymap,history,historyKeymap,undo,redo,indentWithTab} from '@codemirror/commands';
import {syntaxHighlighting,HighlightStyle,indentOnInput,bracketMatching} from '@codemirror/language';
import {closeBrackets,closeBracketsKeymap,autocompletion,completionKeymap} from '@codemirror/autocomplete';
import {search,highlightSelectionMatches,setSearchQuery,SearchQuery,findNext,findPrevious} from '@codemirror/search';
import {tags as t} from '@lezer/highlight';
import {javascript} from '@codemirror/lang-javascript';
import {python} from '@codemirror/lang-python';
import {html} from '@codemirror/lang-html';
import {css} from '@codemirror/lang-css';
import {json} from '@codemirror/lang-json';
import {markdown} from '@codemirror/lang-markdown';
import {StreamLanguage} from '@codemirror/language';
import {java} from '@codemirror/lang-java';
import {cpp} from '@codemirror/lang-cpp';
import {rust} from '@codemirror/lang-rust';
import {go} from '@codemirror/lang-go';
import {php} from '@codemirror/lang-php';
import {sql} from '@codemirror/lang-sql';
import {yaml} from '@codemirror/lang-yaml';
import {xml} from '@codemirror/lang-xml';
import {kotlin,csharp} from '@codemirror/legacy-modes/mode/clike';
import {Filesystem,Directory,Encoding} from '@capacitor/filesystem';
import {Share} from '@capacitor/share';

const $=s=>document.querySelector(s);
const D={
'index.js':`// Pocket Code sandbox
const names = ["Ada", "Linus", "Grace"];

function greet(name) {
  return "Hello, " + name + "!";
}

for (const n of names) {
  console.log(greet(n));
}
console.log(names.length * 3.5);
`,
'index.html':`<!DOCTYPE html>
<html>
<head>
  <link rel="stylesheet" href="style.css">
</head>
<body>
  <h1>Hello from Pocket Code</h1>
  <script src="index.js"><\/script>
</body>
</html>
`,
'style.css':`body {
  font-family: sans-serif;
  background: #1e1f22;
  color: #dfe1e5;
  padding: 24px;
}

h1 {
  color: #56a8f5;
}
`,
'notes.py':`# Python highlighting works too
def total(items):
    return sum(items)

print(total([1, 2, 3]))
`,
'README.md':`# Sandbox

Tap Run on a .js or .html file.
`};
const EXT={js:'js',mjs:'js',jsx:'js',ts:'js',tsx:'js',py:'py',html:'html',htm:'html',css:'css',json:'json',md:'md',java:'java',kt:'kt',kts:'kt',c:'cpp',h:'cpp',cpp:'cpp',cc:'cpp',hpp:'cpp',cs:'cs',rs:'rs',go:'go',php:'php',sql:'sql',yml:'yaml',yaml:'yaml',xml:'xml',svg:'xml'};
const LG={js:'JavaScript',py:'Python',html:'HTML',css:'CSS',json:'JSON',md:'Markdown',java:'Java',kt:'Kotlin',cpp:'C/C++',cs:'C#',rs:'Rust',go:'Go',php:'PHP',sql:'SQL',yaml:'YAML',xml:'XML',txt:'Plain text'};
const kind=n=>EXT[(n||'').split('.').pop().toLowerCase()]||'txt';
const LANG={js:()=>javascript({jsx:true,typescript:true}),py:()=>python(),html:()=>html(),css:()=>css(),json:()=>json(),md:()=>markdown(),java:()=>java(),kt:()=>StreamLanguage.define(kotlin),cpp:()=>cpp(),cs:()=>StreamLanguage.define(csharp),rs:()=>rust(),go:()=>go(),php:()=>php(),sql:()=>sql(),yaml:()=>yaml(),xml:()=>xml()};
const IC={js:['#F0B400','JS','#1E1F22'],ts:['#3178C6','TS','#fff'],py:['#3E7BFA','PY','#fff'],html:['#E8590C','H','#fff'],css:['#A64CDB','C','#fff'],json:['#7B7F87','{}','#fff'],md:['#5F6368','M','#fff'],java:['#E76F00','J','#fff'],kt:['#7F52FF','K','#fff'],c:['#5C8DBC','C','#fff'],h:['#5C8DBC','H','#fff'],cpp:['#5C8DBC','C+','#fff'],cs:['#68217A','C#','#fff'],rs:['#B7410E','RS','#fff'],go:['#00ADD8','GO','#fff'],php:['#777BB4','PHP','#fff'],sql:['#C0392B','SQL','#fff'],yml:['#CB171E','Y','#fff'],yaml:['#CB171E','Y','#fff'],xml:['#E8590C','<>','#fff']};
const icon=n=>{const e=IC[n.split('.').pop().toLowerCase()]||['#7B7F87','·','#fff'];return '<i class="fi" style="background:'+e[0]+';color:'+e[2]+'">'+e[1]+'</i>'};

const hs=HighlightStyle.define([
 {tag:[t.keyword,t.operatorKeyword,t.controlKeyword,t.modifier,t.definitionKeyword],color:'var(--kw)'},
 {tag:[t.string,t.special(t.string),t.regexp],color:'var(--st)'},
 {tag:[t.number,t.bool,t.null,t.atom],color:'var(--nu)'},
 {tag:[t.comment,t.lineComment,t.blockComment],color:'var(--co)',fontStyle:'italic'},
 {tag:[t.function(t.variableName),t.function(t.propertyName),t.className],color:'var(--fn)'},
 {tag:[t.tagName,t.angleBracket],color:'var(--tg)'},
 {tag:[t.propertyName,t.definition(t.propertyName),t.attributeName],color:'var(--pr)'},
 {tag:t.heading,color:'var(--kw)',fontWeight:'600'}
]);
const theme=EditorView.theme({
 '&':{height:'100%',color:'var(--fg)',backgroundColor:'var(--bg)',fontSize:'14px'},
 '.cm-scroller':{fontFamily:'var(--mono)',lineHeight:'20px',overflow:'auto'},
 '.cm-content':{caretColor:'var(--fg)',paddingBottom:'40vh'},
 '&.cm-focused':{outline:'none'},
 '.cm-gutters':{backgroundColor:'var(--bg)',color:'var(--gu)',border:'none',borderRight:'1px solid var(--ln)'},
 '.cm-activeLine':{backgroundColor:'var(--cl)'},
 '.cm-activeLineGutter':{backgroundColor:'var(--cl)',color:'var(--fg)'},
 '.cm-cursor':{borderLeftColor:'var(--fg)'},
 '.cm-selectionBackground,&.cm-focused > .cm-scroller > .cm-selectionLayer .cm-selectionBackground':{backgroundColor:'var(--sel)'},
 '.cm-tooltip':{backgroundColor:'var(--pn)',border:'1px solid var(--ln)',color:'var(--fg)'},
 '.cm-tooltip-autocomplete ul li[aria-selected]':{backgroundColor:'var(--ac)',color:'#fff'},
 '.cm-searchMatch':{backgroundColor:'var(--sel)'}
});

// ---- storage: real files in the app workspace folder ----
const DIR=Directory.Data,ENC=Encoding.UTF8;
const S={files:{},open:[],active:null},cache={};
let cur=null,dl=null,tmr;
const rd=n=>Filesystem.readFile({path:'ws/'+n,directory:DIR,encoding:ENC}).then(r=>r.data);
const wr=n=>Filesystem.writeFile({path:'ws/'+n,data:S.files[n],directory:DIR,encoding:ENC,recursive:true}).catch(()=>{});
const pref=()=>{try{localStorage.setItem('pc2',JSON.stringify({open:S.open,active:S.active}))}catch(e){}};
const sv=()=>{clearTimeout(tmr);const n=S.active;tmr=setTimeout(()=>wr(n),400)};
document.addEventListener('visibilitychange',()=>{if(document.hidden&&S.active)wr(S.active)});

// ---- inline suggestions: faded ghost text, Tab or tap to accept ----
class Ghost extends WidgetType{
  constructor(t){super();this.t=t}
  eq(o){return o.t===this.t}
  toDOM(v){const e=document.createElement('span');e.className='ghost';e.textContent=this.t;e.addEventListener('pointerdown',ev=>{ev.preventDefault();accept(v)});return e}
  ignoreEvent(){return false}
}
function accept(v){
  const g=v.state.field(sgF);if(!g)return false;
  v.dispatch({changes:{from:g.from,to:g.to,insert:g.text},selection:{anchor:g.from+g.cur},userEvent:'input.accept',scrollIntoView:true});
  return true;
}
const sgF=StateField.define({
  create:()=>null,
  update:(v,tr)=>tr.docChanged?(tr.isUserEvent('input')&&!tr.isUserEvent('input.accept')?sug(tr.state,kind(S.active)):null):(tr.selection?null:v),
  provide:f=>EditorView.decorations.from(f,g=>{
    if(!g)return Decoration.none;const w=new Ghost(g.text);
    return Decoration.set([g.to>g.at?Decoration.replace({widget:w}).range(g.at,g.to):Decoration.widget({widget:w,side:1}).range(g.at)]);
  })
});

// ---- editor ----
const ext=n=>[lineNumbers(),highlightActiveLine(),highlightActiveLineGutter(),drawSelection(),history(),indentOnInput(),bracketMatching(),closeBrackets(),autocompletion(),highlightSelectionMatches(),search(),syntaxHighlighting(hs),theme,sgF,Prec.highest(keymap.of([{key:'Tab',run:accept}])),
 keymap.of([...closeBracketsKeymap,...defaultKeymap,...historyKeymap,...completionKeymap,indentWithTab]),(LANG[kind(n)]||(()=>[]))(),
 EditorView.updateListener.of(u=>{if(u.docChanged){S.files[S.active]=u.state.doc.toString();sv()}if(u.selectionSet||u.docChanged)status(u.state)})];
const empty=()=>EditorState.create({doc:'',extensions:[theme,EditorState.readOnly.of(true),EditorView.editable.of(false),placeholder('No file open. Pick one from the Project drawer.')]});
const view=new EditorView({parent:$('#ed'),state:empty()});
function status(s){s=s||view.state;const h=s.selection.main.head,l=s.doc.lineAt(h);$('#pos').textContent=l.number+':'+(h-l.from+1)}
function load(){
  if(cur&&S.files[cur]!==undefined)cache[cur]=view.state;
  cur=S.active;
  if(cur){if(!cache[cur])cache[cur]=EditorState.create({doc:S.files[cur],extensions:ext(cur)});view.setState(cache[cur])}
  else view.setState(empty());
  tabs();tree();status();pref();
}
function ins(s,back){
  if(!S.active)return;view.focus();const r=view.state.selection.main;
  view.dispatch({changes:{from:r.from,to:r.to,insert:s},selection:{anchor:r.from+s.length-(back||0)},userEvent:'input.type',scrollIntoView:true});
}

// ---- tabs, drawer, files ----
function tabs(){
  const tb=$('#tabs');tb.innerHTML='';
  S.open.forEach(n=>{
    const d=document.createElement('div');d.className='tab'+(n===S.active?' on':'');
    d.innerHTML=icon(n)+'<span></span><button>×</button>';
    d.children[1].textContent=n;d.lastChild.setAttribute('aria-label','Close '+n);
    d.onclick=()=>openF(n);d.lastChild.onclick=e=>{e.stopPropagation();closeF(n)};
    tb.appendChild(d);
  });
  const a=tb.querySelector('.on');if(a)a.scrollIntoView({inline:'nearest',block:'nearest'});
  $('#cf').textContent=S.active||'';
  $('#lg').textContent=S.active?'UTF-8   LF   2 spaces   '+LG[kind(S.active)]:'';
}
function tree(){
  const l=$('#fl');l.innerHTML='';
  Object.keys(S.files).sort().forEach(n=>{
    const r=document.createElement('div');r.className='row'+(n===S.active?' on':'');
    r.innerHTML=icon(n)+'<span></span><button class="x"></button>';
    r.children[1].textContent=n;
    const x=r.lastChild;x.textContent=dl===n?'Delete?':'×';if(dl===n)x.classList.add('sure');
    x.setAttribute('aria-label','Delete '+n);
    x.onclick=e=>{e.stopPropagation();
      if(dl===n){
        delete S.files[n];delete cache[n];S.open=S.open.filter(o=>o!==n);
        if(S.active===n)S.active=S.open[S.open.length-1]||null;
        dl=null;Filesystem.deleteFile({path:'ws/'+n,directory:DIR}).catch(()=>{});load();
      }else{dl=n;tree()}};
    r.onclick=()=>{openF(n);drawer(0)};
    l.appendChild(r);
  });
}
function openF(n){if(!S.open.includes(n))S.open.push(n);S.active=n;dl=null;load()}
function closeF(n){
  const i=S.open.indexOf(n);S.open.splice(i,1);
  if(S.active===n)S.active=S.open[Math.min(i,S.open.length-1)]||null;
  load();
}
function drawer(o){document.body.classList.toggle('o',!!o);if(o)tree()}
$('#menu').onclick=()=>drawer(1);$('#scrim').onclick=()=>drawer(0);
$('#nb').onclick=()=>{const i=$('#nf');i.hidden=false;i.value='';i.focus()};
$('#nf').onkeydown=async e=>{
  if(e.key!=='Enter')return;
  const n=e.target.value.trim().replace(/[\/\\]/g,'');if(!n)return;
  if(!(n in S.files)){S.files[n]='';await wr(n)}
  e.target.hidden=true;openF(n);drawer(0);
};
$('#ib').onclick=()=>$('#if').click();
$('#if').onchange=async e=>{
  const fs=[...e.target.files];let first=null;
  for(const f of fs){S.files[f.name]=await f.text();delete cache[f.name];await wr(f.name);first=first||f.name}
  e.target.value='';if(first){openF(first);drawer(0)}
};
$('#sb').onclick=async()=>{
  const n=S.active;if(!n)return;
  try{
    await Filesystem.writeFile({path:n,data:S.files[n],directory:Directory.Cache,encoding:ENC});
    const {uri}=await Filesystem.getUri({path:n,directory:Directory.Cache});
    await Share.share({title:n,files:[uri]});
  }catch(e){
    const a=document.createElement('a');a.href=URL.createObjectURL(new Blob([S.files[n]]));a.download=n;a.click();
  }
};
$('#tg').onclick=()=>{
  const r=document.documentElement,c=r.dataset.theme||(matchMedia('(prefers-color-scheme: dark)').matches?'dark':'light');
  r.dataset.theme=c==='dark'?'light':'dark';
  try{localStorage.setItem('pocketcode1t',r.dataset.theme)}catch(e){}
};
try{const th=localStorage.getItem('pocketcode1t');if(th)document.documentElement.dataset.theme=th}catch(e){}

// ---- key bar, find, run ----
const K=[['⚡'],['Tab','  '],['(','()',1],[')',')'],['{','{}',1],['}','}'],['[','[]',1],[']',']'],['<','<'],['>','>'],['"','""',1],["'","''",1],[';',';'],['=','='],['/','/'],['↶'],['↷']];
const kb=$('#keys');
K.forEach(([l,s,b])=>{
  const e=document.createElement('button');e.textContent=l;
  e.setAttribute('aria-label',l==='⚡'?'Shortcuts':l==='↶'?'Undo':l==='↷'?'Redo':'Insert '+l);
  e.onclick=()=>{if(l==='⚡'){shortcuts();return}if(!S.active)return;if(l==='↶'){view.focus();undo(view)}else if(l==='↷'){view.focus();redo(view)}else if(!(l==='Tab'&&accept(view)))ins(s,b)};
  kb.appendChild(e);
});
kb.onpointerdown=e=>e.preventDefault();
const sc=$('#sc');
function shortcuts(){drawer(0);sc.hidden=false;$('#sq').value='';listSC()}
function listSC(){
  const k=kind(S.active),q=$('#sq').value.toLowerCase(),box=$('#sg');box.innerHTML='';$('#sl').textContent=S.active?LG[k]:'';
  (SN[k]||[]).filter(([ns,t])=>!q||ns.join(' ').includes(q)||t.toLowerCase().includes(q)).forEach(([ns,t])=>{
    const r=document.createElement('div');r.className='si';r.innerHTML='<b></b><span></span>';
    r.children[0].textContent=ns.join(' / ');r.children[1].textContent=t.replace('¦','').split('\n')[0];
    r.onclick=()=>{sc.hidden=true;insSnip(t)};box.appendChild(r);
  });
  if(!box.children.length)box.textContent=S.active?'No shortcuts for this file type.':'Open a file first.';
}
function insSnip(t){
  if(!S.active)return;const r=view.state.selection.main,ind=view.state.doc.lineAt(r.from).text.match(/^\s*/)[0],e=expand(t,kind(S.active),ind);
  view.focus();view.dispatch({changes:{from:r.from,to:r.to,insert:e.text},selection:{anchor:r.from+e.cur},userEvent:'input.type',scrollIntoView:true});
}
$('#scb').onclick=shortcuts;$('#sx').onclick=()=>{sc.hidden=true};$('#sq').oninput=listSC;
function find(d){
  const q=$('#fq').value;if(!q||!S.active){$('#fc').textContent='';return}
  view.dispatch({effects:setSearchQuery.of(new SearchQuery({search:q}))});
  const n=view.state.doc.toString().toLowerCase().split(q.toLowerCase()).length-1;
  $('#fc').textContent=n?n+' found':'No results';
  if(n&&d)(d>0?findNext:findPrevious)(view);
}
$('#findb').onclick=()=>{const f=$('#fd');f.hidden=!f.hidden;if(!f.hidden)$('#fq').focus()};
$('#fx').onclick=()=>{$('#fd').hidden=true};
$('#fq').oninput=()=>find(0);
$('#fq').onkeydown=e=>{if(e.key==='Enter')find(1)};
$('#fn').onclick=()=>find(1);$('#fp').onclick=()=>find(-1);
function run(){
  const n=S.active;if(!n)return;
  const k=kind(n),ro=$('#ro'),rf=$('#rf');
  $('#rn').hidden=false;$('#rt').textContent=n;rf.hidden=true;ro.hidden=false;
  if(k==='js'){
    const out=[],f=(...a)=>out.push(a.map(x=>typeof x==='object'?JSON.stringify(x):String(x)).join(' '));
    try{new Function('console',S.files[n])({log:f,info:f,warn:f,error:f})}catch(e){out.push('Uncaught '+e.message)}
    ro.textContent=(out.join('\n')||'(no output)')+'\n\nProcess finished';
  }else if(k==='html'){
    const h=S.files[n]
      .replace(/<link[^>]*href="([^"]+)"[^>]*>/g,(m,p)=>p in S.files?'<style>'+S.files[p]+'</style>':m)
      .replace(/<script[^>]*src="([^"]+)"[^>]*><\/script>/g,(m,p)=>p in S.files?'<script>'+S.files[p]+'<\/script>':m);
    ro.hidden=true;rf.hidden=false;rf.srcdoc=h;
  }else ro.textContent='Run works with .js and .html files.';
}
$('#runb').onclick=run;$('#rx').onclick=()=>{$('#rn').hidden=true};
const vv=window.visualViewport;
if(vv){const f=()=>{document.documentElement.style.height=vv.height+'px';scrollTo(0,0)};vv.addEventListener('resize',f);vv.addEventListener('scroll',()=>scrollTo(0,0));f()}

// ---- start ----
(async()=>{
  let l=null;
  try{l=(await Filesystem.readdir({path:'ws',directory:DIR})).files.map(f=>f.name)}catch(e){}
  if(!l||!l.length){S.files={...D};await Promise.all(Object.keys(D).map(wr))}
  else for(const n of l)try{S.files[n]=await rd(n)}catch(e){}
  let p={};try{p=JSON.parse(localStorage.getItem('pc2'))||{}}catch(e){}
  S.open=(p.open||['index.js']).filter(n=>n in S.files);
  S.active=p.active in S.files?p.active:S.open[0]||null;
  if(S.active&&!S.open.includes(S.active))S.open.push(S.active);
  load();
})();
