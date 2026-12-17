import {EditorView,keymap,lineNumbers,highlightActiveLine,highlightActiveLineGutter,drawSelection,placeholder,Decoration,WidgetType,ViewPlugin} from '@codemirror/view';
import {EditorState,StateField,Prec,Compartment} from '@codemirror/state';
import {sug} from './sug.mjs';
import {SN,expand} from './snip.mjs';
import {defaultKeymap,history,historyKeymap,undo,redo,indentWithTab,toggleComment,moveLineUp,moveLineDown,copyLineDown} from '@codemirror/commands';
import {syntaxHighlighting,HighlightStyle,indentOnInput,bracketMatching,foldGutter,foldKeymap,codeFolding,syntaxTree} from '@codemirror/language';
import {closeBrackets,closeBracketsKeymap,autocompletion,completionKeymap} from '@codemirror/autocomplete';
import {search,highlightSelectionMatches,setSearchQuery,SearchQuery,findNext,findPrevious,replaceNext,replaceAll,getSearchQuery} from '@codemirror/search';
import {lint, linter} from '@codemirror/lint';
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
import {Capacitor} from '@capacitor/core';
import {Folder} from './folder.js';
import {TEMPLATES,templateFiles,suggestName} from './templates.js';
import {isFormFile,newForm,serializeForm,generateJava,javaPathFor,classNameFromFormPath} from './swing.js';
import {createDesigner} from './designer.js';
import { convertJavaToForm } from './converter.mjs';
import { getLinter } from './lint.mjs';
import {zipSync,unzipSync,strToU8,strFromU8} from 'fflate';

const $=s=>document.querySelector(s);
const EXT={js:'js',mjs:'js',jsx:'js',ts:'js',tsx:'js',py:'py',html:'html',htm:'html',css:'css',json:'json',md:'md',java:'java',kt:'kt',kts:'kt',c:'cpp',h:'cpp',cpp:'cpp',cc:'cpp',hpp:'cpp',cs:'cs',rs:'rs',go:'go',php:'php',sql:'sql',yml:'yaml',yaml:'yaml',xml:'xml',svg:'xml'};
const LG={js:'JavaScript',py:'Python',html:'HTML',css:'CSS',json:'JSON',md:'Markdown',java:'Java',kt:'Kotlin',cpp:'C/C++',cs:'C#',rs:'Rust',go:'Go',php:'PHP',sql:'SQL',yaml:'YAML',xml:'XML',form:'Swing Form',txt:'Plain text'};
const kind=n=>isFormFile(n)?'form':(EXT[(n||'').split('.').pop().toLowerCase()]||'txt');
const LANG={js:()=>javascript({jsx:true,typescript:true}),py:()=>python(),html:()=>html(),css:()=>css(),json:()=>json(),md:()=>markdown(),java:()=>java(),kt:()=>StreamLanguage.define(kotlin),cpp:()=>cpp(),cs:()=>StreamLanguage.define(csharp),rs:()=>rust(),go:()=>go(),php:()=>php(),sql:()=>sql(),yaml:()=>yaml(),xml:()=>xml(),form:()=>json()};
const IC={js:['#F0B400','JS','#1E1F22'],ts:['#3178C6','TS','#fff'],py:['#3E7BFA','PY','#fff'],html:['#E8590C','H','#fff'],css:['#A64CDB','C','#fff'],json:['#7B7F87','{}','#fff'],md:['#5F6368','M','#fff'],java:['#E76F00','J','#fff'],kt:['#7F52FF','K','#fff'],c:['#5C8DBC','C','#fff'],h:['#5C8DBC','H','#fff'],cpp:['#5C8DBC','C+','#fff'],cs:['#68217A','C#','#fff'],rs:['#B7410E','RS','#fff'],go:['#00ADD8','GO','#fff'],php:['#777BB4','PHP','#fff'],sql:['#C0392B','SQL','#fff'],yml:['#CB171E','Y','#fff'],yaml:['#CB171E','Y','#fff'],xml:['#E8590C','<>','#fff'],form:['#3574F0','UI','#fff']};
const icon=n=>{const k=isFormFile(n)?'form':n.split('.').pop().toLowerCase();const e=IC[k]||['#7B7F87','·','#fff'];return '<i class="fi" aria-hidden="true" data-t="'+e[1]+'" style="background:'+e[0]+';color:'+e[2]+'"></i>'};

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
 '&':{height:'100%',color:'var(--fg)',backgroundColor:'var(--bg)'},
 '.cm-scroller':{fontFamily:'var(--mono)',overflow:'auto'},
 '.cm-content':{caretColor:'var(--fg)',paddingBottom:'40vh'},
 '&.cm-focused':{outline:'none'},
 '.cm-gutters':{backgroundColor:'var(--bg)',color:'var(--gu)',border:'none'},
 '.cm-lineNumbers .cm-gutterElement':{padding:'0 10px 0 14px',minWidth:'38px'},
 '.cm-foldGutter .cm-gutterElement':{padding:'0 3px',color:'var(--dm)'},
 '.cm-activeLine':{backgroundColor:'var(--cl)'},
 '.cm-activeLineGutter':{backgroundColor:'transparent',color:'var(--fg)'},
 '.cm-cursor,.cm-dropCursor':{borderLeftColor:'var(--fg)',borderLeftWidth:'2px'},
 '.cm-selectionBackground,&.cm-focused > .cm-scroller > .cm-selectionLayer .cm-selectionBackground':{backgroundColor:'var(--esel)'},
 '.cm-matchingBracket':{backgroundColor:'var(--sel)',outline:'1px solid var(--ac)'},
 '.cm-tooltip':{backgroundColor:'var(--pn)',border:'1px solid var(--ln)',color:'var(--fg)'},
 '.cm-tooltip-autocomplete ul li[aria-selected]':{backgroundColor:'var(--ac)',color:'#fff'},
 '.cm-searchMatch':{backgroundColor:'var(--sel)',borderRadius:'2px'},
 '.cm-searchMatch-selected':{backgroundColor:'var(--ac)',color:'#fff'}
});

// ---- state ----
// S.files is keyed by a workspace path ("src/app.js") inside the folder the user
// opened. V.nodes is the tree: path -> {id,name,path,parent,dir,...}.
const S={files:{},open:[],active:null};
const V={mode:'none',root:null,nodes:{},dirty:new Set(),stats:{}};
let cache={},cur=null,dl=null,tmr,bnRun=null;
const rawForms=new Set();
let designer=null;
const npath=(p,n)=>p?p+'/'+n:n;
const base=p=>p?p.slice(p.lastIndexOf('/')+1):'';
const dirOf=p=>p&&p.includes('/')?p.slice(0,p.lastIndexOf('/')):'';

const toast=m=>{const e=$('#to');e.textContent=m;e.hidden=false;clearTimeout(toast.t);toast.t=setTimeout(()=>{e.hidden=true},2200)};
const banner=(msg,label,fn)=>{$('#bt').textContent=msg;$('#bb').textContent=label;$('#bn').hidden=false;bnRun=fn};
$('#bb').onclick=()=>{$('#bn').hidden=true;const f=bnRun;bnRun=null;if(f)f()};
$('#bx').onclick=()=>{$('#bn').hidden=true;bnRun=null};

// Share/export files go through the cache directory; workspace files live in the
// folder the user picked, so nothing is copied into app storage.
const ENC=Encoding.UTF8;

// ---- folder storage API ----
const F={
  async read(path){
    const n=V.nodes[path];if(!n)throw new Error('No such file');
    const r=await Folder.read({id:n.id});
    V.stats[path]={mtime:r.mtime||0,size:r.size||0};
    return r.data;
  },
  async write(path,data){
    const n=V.nodes[path];if(!n)throw new Error('No such file');
    const r=await Folder.write({id:n.id,data});
    V.stats[path]={mtime:r.mtime||0,size:r.size||0};
    n.mtime=r.mtime||0;n.size=r.size||0;
    return r;
  },
  async stat(path){
    const n=V.nodes[path];if(!n)return null;
    const r=await Folder.stat({id:n.id});
    return {mtime:r.mtime||0,size:r.size||0};
  },
  async create(parent,name,dir){
    return await Folder.create({parentId:V.nodes[parent].id,name,dir:!!dir});
  },
  async remove(node){
    await Folder.remove({id:node.id});
  }
};

// ---- tree loading ----
async function loadKids(p){
  const pn=V.nodes[p];if(!pn||!pn.dir)return [];
  if(!pn.loaded){
    const {files}=await Folder.list({id:pn.id});
    for(const f of files){
      const path=npath(p,f.name),old=V.nodes[path];
      if(old&&old.id===f.id){old.size=f.size||0;old.mtime=f.mtime||0}
      else V.nodes[path]={id:f.id,name:f.name,path,parent:p,dir:!!f.dir,size:f.size||0,mtime:f.mtime||0,loaded:false,expanded:false};
    }
    pn.loaded=true;
  }
  return kidsOf(p);
}
const kidsOf=p=>Object.values(V.nodes).filter(n=>n.parent===p&&n.path!=='');
function addNode(parent,r){
  invalidateIndex();
  const path=npath(parent,r.name);
  if(V.nodes[path])return V.nodes[path];
  V.nodes[path]={id:r.id||path,name:r.name,path,parent,dir:!!r.dir,size:r.size||0,mtime:r.mtime||0,loaded:false,expanded:false};
  return V.nodes[path];
}
async function refresh(p){const n=V.nodes[p];if(n){n.loaded=false;await loadKids(p)}}
async function ensurePath(path){
  const parts=path.split('/');let p='';
  for(const part of parts){if(!V.nodes[npath(p,part)])await loadKids(p);p=npath(p,part)}
  return V.nodes[path]||null;
}

function resetWorkspace(){
  clearTimeout(tmr);invalidateIndex();
  V.mode='none';V.root=null;V.nodes={};
  S.files={};S.open=[];S.active=null;cache={};cur=null;V.dirty.clear();V.stats={};
  rawForms.clear();if(designer)designer.reset();
  $('#bn').hidden=true;bnRun=null;
  $('#rn').hidden=true;$('#fd').hidden=true;$('#qk').hidden=true;$('#ff').hidden=true;$('#np').hidden=true;
  $('#designer').hidden=true;$('#ed').hidden=false;$('#recent').hidden=true;
}

async function mount(root){
  resetWorkspace();
  V.mode='folder';V.root={id:root.id,name:root.name||'folder'};V.nodes={};
  V.nodes['']={id:root.id,name:root.name||'folder',path:'',parent:null,dir:true,loaded:false,expanded:true,size:0,mtime:0};
  await loadKids('');
  addRecent(root.name||'folder',root.id);
}

// ---- prefs ----
function savePref(){
  try{
    localStorage.setItem('pc3',JSON.stringify({
      open:S.open,active:S.active,mode:V.mode,
      expanded:Object.values(V.nodes).filter(n=>n.path&&n.dir&&n.expanded).map(n=>n.path)
    }))
  }catch(e){}
}
function readPref(){try{return JSON.parse(localStorage.getItem('pc3'))||{}}catch(e){return{}}}

// ---- editor settings ----
// Stored separately from the workspace pref so a settings change never touches it.
const EK='pc4';
const ED={font:14,tab:2,wrap:false,gut:true,big:false,openInBrowser:false};
try{Object.assign(ED,JSON.parse(localStorage.getItem(EK))||{})}catch(e){}
const saveED=()=>{try{localStorage.setItem(EK,JSON.stringify(ED))}catch(e){}};

// ---- recent projects ----
const RK='pc7';
const MAX_RECENT=8;
let recentProjects=[];
function loadRecent(){try{recentProjects=JSON.parse(localStorage.getItem(RK))||[]}catch(e){recentProjects=[]}}
function saveRecent(){try{localStorage.setItem(RK,JSON.stringify(recentProjects))}catch(e){}}
function addRecent(name,id){
  recentProjects=recentProjects.filter(r=>r.id!==id);
  recentProjects.unshift({name,id,time:Date.now()});
  if(recentProjects.length>MAX_RECENT)recentProjects.length=MAX_RECENT;
  saveRecent();
}
function removeRecent(id){recentProjects=recentProjects.filter(r=>r.id!==id);saveRecent()}
loadRecent();
const cfgC=new Compartment(),gutC=new Compartment();
const cfgExt=()=>[EditorState.tabSize.of(ED.tab),ED.wrap?EditorView.lineWrapping:[],
  EditorView.theme({'&':{fontSize:ED.font+'px'},'.cm-scroller':{lineHeight:Math.round(ED.font*1.5)+'px'}})];
const gutExt=()=>ED.gut?[lineNumbers(),highlightActiveLineGutter(),foldGutter()]:[];
function applyED(){
  saveED();
  document.body.classList.toggle('big',!!ED.big);
  if(S.active!=null)view.dispatch({effects:[cfgC.reconfigure(cfgExt()),gutC.reconfigure(gutExt())]});
  status();tabs();syncSettings();
}
document.body.classList.toggle('big',!!ED.big);

// ---- inline suggestions ----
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

// The built-in search highlighter only paints while its own panel is open, so
// our find bar gets its own mark pass over the visible ranges.
const matchMark=Decoration.mark({class:'cm-searchMatch'});
const selMark=Decoration.mark({class:'cm-searchMatch cm-searchMatch-selected'});
const searchHi=ViewPlugin.fromClass(class{
  constructor(v){this.view=v;this.decorations=this.build()}
  update(u){
    const a=getSearchQuery(u.startState),b=getSearchQuery(u.state);
    if(u.docChanged||u.selectionSet||u.viewportChanged||a!==b)this.decorations=this.build();
  }
  build(){
    const q=getSearchQuery(this.view.state);
    if(!q||!q.valid)return Decoration.none;
    const rs=[];
    for(const {from,to} of this.view.visibleRanges){
      const cur=q.getCursor(this.view.state,from,to);
      for(let m=cur.next();!m.done;m=cur.next()){
        const a=m.value.from,b=m.value.to;
        const sel=this.view.state.selection.ranges.some(r=>r.from===a&&r.to===b);
        rs.push((sel?selMark:matchMark).range(a,b));
      }
    }
    return Decoration.set(rs,true);
  }
},{decorations:v=>v.decorations});

// ---- editor ----
const keyF=Prec.highest(keymap.of([
  {key:'Mod-f',run:()=>{findOpen();return true}},
  {key:'Mod-p',run:()=>{quickOpen();return true}},
  {key:'Mod-s',run:()=>{saveNow();return true}},
  {key:'Mod-b',run:()=>{toggleSidebar();return true}},
  {key:'Mod-w',run:()=>{if(S.active==null)return false;closeF(S.active);return true}},
  {key:'Mod-Shift-p',run:()=>{openPalette();return true}},
  {key:'Mod-Shift-f',run:()=>{openFindFiles(false);return true}},
  {key:'Mod-Shift-h',run:()=>{openFindFiles(true);return true}},
  {key:'Mod-g',run:()=>{goLine();return true}},
  {key:'Mod-/',run:toggleComment},
  {key:'Alt-ArrowUp',run:moveLineUp},
  {key:'Alt-ArrowDown',run:moveLineDown},
  {key:'Shift-Alt-ArrowDown',run:copyLineDown},
  {key:'Tab',run:accept}
]));
const ext=n=>[keyF,EditorView.contentAttributes.of({'aria-label':'Code editor: '+base(n)}),highlightActiveLine(),drawSelection(),history(),indentOnInput(),bracketMatching(),closeBrackets(),autocompletion(),highlightSelectionMatches(),search(),searchHi,codeFolding(),syntaxHighlighting(hs),theme,cfgC.of(cfgExt()),gutC.of(gutExt()),sgF,
 linter(getLinter(kind(n))),keymap.of([...closeBracketsKeymap,...defaultKeymap,...historyKeymap,...foldKeymap,...completionKeymap,indentWithTab]),(LANG[kind(n)]||(()=>[]))(),
 EditorView.updateListener.of(u=>{if(u.docChanged&&S.active){if(!V.dirty.has(S.active)){V.dirty.add(S.active);tabState()}sv()}if(u.selectionSet||u.docChanged)status(u.state)})];
const empty=()=>EditorState.create({doc:'',extensions:[theme,EditorState.readOnly.of(true),EditorView.editable.of(false),EditorView.contentAttributes.of({'aria-label':'Code editor, no file open'}),placeholder(V.mode==='folder'?'Select a file from the Project drawer, or create one.':'No folder open. Use Open folder… to choose a folder on your phone.')]});
const view=new EditorView({parent:$('#ed'),state:empty()});
// Big files: do not rebuild the whole document string on every keypress. The live
// editor state is the source of truth; text is materialised when saving or when a
// feature (run, share, search) asks for it.
const docText=n=>{
  if(n==null)return '';
  if(isFormFile(n)&&!rawForms.has(n))return S.files[n]!==undefined?S.files[n]:'';
  if(n===S.active)return view.state.doc.toString();
  const st=cache[n];
  return st?st.doc.toString():(S.files[n]!==undefined?S.files[n]:'');
};
const sv=()=>{
  clearTimeout(tmr);const n=S.active;if(n==null)return;
  const big=view.state.doc.length>200000;
  tmr=setTimeout(()=>wr(n),big?1200:400);
};
async function wr(n){
  if(isFormFile(n)&&!rawForms.has(n)){
    if(designer&&designer.activePath()===n)return await designer.flush();
    try{
      const data=S.files[n]!==undefined?S.files[n]:await F.read(n);
      S.files[n]=data;
      await F.write(n,data);
      if(V.dirty.delete(n))tabState();
      return true;
    }catch(e){toast('Save failed: '+base(n));return false}
  }
  try{
    const data=docText(n);
    S.files[n]=data;
    await F.write(n,data);
    if(V.dirty.delete(n))tabState();
    return true;
  }catch(e){
    if(!V.dirty.has(n)){V.dirty.add(n);tabState()}
    toast('Save failed: '+base(n));
    return false;
  }
}
async function saveNow(){
  if(S.active==null||S.files[S.active]===undefined)return false;
  clearTimeout(tmr);
  const n=S.active,ok=await wr(n);
  for(const p of S.open){
    if(p!==n&&V.dirty.has(p))await wr(p);
  }
  if(ok)toast('Saved '+base(n));
  return ok;
}
document.addEventListener('visibilitychange',()=>{if(document.hidden&&S.active)wr(S.active)});

function status(s){
  if(designer&&designer.isActive()){$('#pos').textContent=designer.mode()==='preview'?'Preview':'Design';return}
  s=s||view.state;const h=s.selection.main.head,l=s.doc.lineAt(h);$('#pos').textContent=l.number+':'+(h-l.from+1);
}
function renderRecent(){
  const box=$('#recentList');const wrap=$('#recent');
  if(!box||!wrap)return;
  if(recentProjects.length===0){wrap.hidden=true;return}
  wrap.hidden=false;
  box.innerHTML='';
  for(const r of recentProjects){
    const row=document.createElement('div');row.className='rrow';
    row.innerHTML='<span class="rname"></span><button class="rdel" aria-label="Remove">×</button>';
    row.querySelector('.rname').textContent=r.name;
    row.onclick=()=>{pickFolderById(r.id,r.name)};
    row.querySelector('.rdel').onclick=e=>{e.stopPropagation();removeRecent(r.id);renderRecent()};
    box.appendChild(row);
  }
}
async function pickFolderById(id,name){
  if(!Capacitor.isNativePlatform()){toast('Opening folders needs the Android app');return}
  try{
    if(S.active!=null)await wr(S.active);
    const r=await Folder.current();
    if(r&&r.id===id){await mount(r);load();return}
    toast('Folder access changed — please pick it again');
    pickFolder();
  }catch(e){toast('Could not open folder')}
}
function load(){
  if(cur!=null&&S.files[cur]!==undefined){
    if(isFormFile(cur)&&!rawForms.has(cur)){
      if(V.dirty.has(cur)&&designer&&designer.activePath()===cur)designer.flush();
    }else{
      clearTimeout(tmr);
      cache[cur]=view.state;S.files[cur]=view.state.doc.toString();
      if(V.dirty.has(cur))wr(cur);
    }
  }
  cur=S.active;
  const formMode=cur!=null&&isFormFile(cur)&&!rawForms.has(cur);
  if(formMode){
    $('#ed').hidden=true;
    $('#designer').hidden=false;
    if(designer)designer.show(cur,S.files[cur]||'');
    else view.setState(empty());
  }else{
    $('#designer').hidden=true;
    $('#ed').hidden=false;
    if(cur!=null&&S.files[cur]!==undefined){
      if(!cache[cur])cache[cur]=EditorState.create({doc:S.files[cur],extensions:ext(cur)});
      view.setState(cache[cur]);
      view.dispatch({effects:[cfgC.reconfigure(cfgExt()),gutC.reconfigure(gutExt())]});
    }else view.setState(empty());
  }
  tabs();tree();status();renderKeys();renderRecent();savePref();syncDesignerStatus();
}
function ins(s,back){
  if(!S.active)return;view.focus();const r=view.state.selection.main;
  view.dispatch({changes:{from:r.from,to:r.to,insert:s},selection:{anchor:r.from+s.length-(back||0)},userEvent:'input.type',scrollIntoView:true});
}

// ---- navigation bar (breadcrumbs) ----
async function reveal(p){
  const parts=p?p.split('/'):[];
  let acc='';
  for(const s of parts){
    acc=npath(acc,s);const n=V.nodes[acc];
    if(n&&n.dir){n.expanded=true;try{await loadKids(acc)}catch(e){}}
  }
  tree();drawer(1);
  const row=[...document.querySelectorAll('#fl .row')].find(r=>r.dataset.path===p);
  if(row)row.scrollIntoView({block:'nearest'});
}
function renderNav(){
  const box=$('#nav');if(!box)return;
  box.innerHTML='';
  if(V.mode!=='folder'||S.active==null){box.hidden=true;return}
  box.hidden=false;
  const seg=(label,path,last)=>{
    if(box.children.length){const sp=document.createElement('span');sp.className='nsep';sp.textContent='›';sp.setAttribute('aria-hidden','true');box.appendChild(sp)}
    if(last){
      const cur=document.createElement('span');cur.className='nseg cur';cur.title=S.active;
      cur.innerHTML=icon(S.active);
      const t=document.createElement('span');t.textContent=base(S.active);cur.appendChild(t);
      box.appendChild(cur);
    }else{
      const b=document.createElement('button');b.type='button';b.className='nseg';b.textContent=label;
      b.title='Show in project';b.onclick=()=>reveal(path);
      box.appendChild(b);
    }
  };
  seg(V.root.name,'',false);
  const parts=S.active.split('/');let acc='';
  parts.forEach((s,i)=>{acc=npath(acc,s);seg(s,acc,i===parts.length-1)});
}
function saveState(){
  const s=$('#sbsave');if(!s)return;
  s.hidden=S.active==null;
  const d=S.active!=null&&V.dirty.has(S.active);
  s.textContent=d?'Unsaved':'Saved';
  s.classList.toggle('dirty',d);
}
// ---- tabs ----
function tabs(){
  const tb=$('#tabs');tb.innerHTML='';
  S.open.forEach(n=>{
    const d=document.createElement('div');d.className='tab'+(n===S.active?' on':'');
    d.setAttribute('role','tab');d.setAttribute('aria-selected',n===S.active?'true':'false');d.setAttribute('aria-label',n);
    d.tabIndex=0;
    d.innerHTML=icon(n)+'<span></span>'+(V.dirty.has(n)?'<em class="dt" aria-hidden="true"></em>':'')+'<button></button>';
    d.children[1].textContent=base(n);d.title=n;
    d.lastChild.setAttribute('aria-label','Close '+base(n));
    d.onclick=()=>openF(n);d.lastChild.onclick=e=>{e.stopPropagation();closeF(n)};
    d.onkeydown=e=>{
      if(e.target!==d)return;
      if(e.key==='Enter'||e.key===' '){e.preventDefault();openF(n)}
      else if(e.key==='ArrowRight'||e.key==='ArrowLeft'){
        e.preventDefault();
        const i=S.open.indexOf(n),j=(i+(e.key==='ArrowRight'?1:-1)+S.open.length)%S.open.length;
        const next=tb.children[j];if(next)next.focus();
      }
    };
    tb.appendChild(d);
  });
  const a=tb.querySelector('.on');if(a)a.scrollIntoView({inline:'nearest',block:'nearest'});
  renderNav();saveState();
  $('#sblang').textContent=S.active?LG[kind(S.active)]:'';
  $('#sbind').textContent=ED.tab+' spaces';
}
function tabState(){
  document.querySelectorAll('#tabs .tab').forEach((d,i)=>{
    const on=V.dirty.has(S.open[i]),dot=d.querySelector('.dt');
    if(on&&!dot){const em=document.createElement('em');em.className='dt';em.setAttribute('aria-hidden','true');d.insertBefore(em,d.lastChild)}
    else if(!on&&dot)dot.remove();
  });
  saveState();
}

// ---- project tree ----
function syncModeUI(){
  const on=V.mode==='folder';
  const hasFile=on&&S.active!=null;
  $('#emp').hidden=on;
  $('#wname').textContent=on?V.root.name:'No folder open';
  $('#croot').textContent=on?V.root.name:'Pocket Code';
  $('#sbfn').textContent=on?V.root.name:'No folder';
  $('#rrun').disabled=!hasFile;
  $('#pnew').disabled=!on;
  for(const id of ['#clf','#npb','#nb','#nfd','#ib','#izb','#ezb','#glb','#gfb','#ffb'])$(id).hidden=!on;
  for(const id of ['#dcreate','#dnav','#dtransfer']){const g=$(id);if(g)g.hidden=!on}
  $('#sb').hidden=!hasFile;
  $('#findb').hidden=!hasFile||!!(designer&&designer.isActive());
  $('#runb').hidden=!hasFile;
  const showDsg=hasFile&&(kind(S.active)==='java'||kind(S.active)==='form');
  $('#dsg').hidden=!showDsg;
  $('#rdsg').hidden=!showDsg;
  $('#dsg').classList.toggle('on',!!(designer&&designer.isActive()));
  if(!on)$('#nf').hidden=true;
  renderNav();
}

function tree(){
  const l=$('#fl');l.innerHTML='';
  if(V.mode!=='folder'){
    const note=document.createElement('div');note.className='treenote';
    note.textContent='No folder open yet. Use “Open folder…” below to pick a folder on your phone.';
    l.appendChild(note);syncModeUI();syncMenu();return;
  }
  const walk=(parent,depth)=>{
    const kids=kidsOf(parent).sort((a,b)=>(b.dir-a.dir)||a.name.localeCompare(b.name));
    for(const n of kids){
      const r=document.createElement('div');
      r.className='row'+(n.path===S.active?' on':'');
      r.dataset.path=n.path;
      r.style.paddingLeft=(8+depth*14)+'px';
      r.setAttribute('role','treeitem');r.setAttribute('aria-level',String(depth+1));
      r.setAttribute('aria-label',n.name+(n.dir?(n.expanded?', expanded':', collapsed'):''));
      if(n.dir)r.setAttribute('aria-expanded',n.expanded?'true':'false');
      if(n.path===S.active)r.setAttribute('aria-selected','true');
      r.tabIndex=0;
      r.innerHTML=(n.dir?'<span class="chev" aria-hidden="true" data-c="'+(n.expanded?'▾':'▸')+'"></span>':'<span class="sp"></span>')+(n.dir?'<i class="fld"></i>':icon(n.name))+'<span></span><button class="act" aria-label="Actions for '+n.name+'"></button>';
      r.children[2].textContent=n.name;
      const act=r.lastChild;
      act.onclick=e=>{e.stopPropagation();nodeSheet(n)};
      const open=()=>{if(n.dir)toggleDir(n.path);else{openF(n.path);drawer(0)}};
      r.onclick=open;
      r.onkeydown=e=>{if(e.target!==r)return;if(e.key==='Enter'||e.key===' '){e.preventDefault();open()}};
      l.appendChild(r);
      if(n.dir&&n.expanded)walk(n.path,depth+1);
    }
  };
  walk('',0);
  syncModeUI();syncMenu();
}

async function toggleDir(path){
  const n=V.nodes[path];if(!n||!n.dir)return;
  n.expanded=!n.expanded;
  if(n.expanded){try{await loadKids(path)}catch(e){n.expanded=false;toast('Could not open folder')}}
  tree();savePref();
}

async function openF(path){
  const n=V.nodes[path];
  if(n&&n.dir){toggleDir(path);return}
  try{if(!(path in S.files))S.files[path]=await F.read(path)}
  catch(e){toast('Could not open '+base(path));return}
  if(!S.open.includes(path))S.open.push(path);
  S.active=path;dl=null;load();
}
function closeF(n){
  if(n!==S.active&&V.dirty.has(n))wr(n);
  if(n===S.active&&isFormFile(n)&&!rawForms.has(n)&&designer&&designer.activePath()===n)designer.flush();
  const i=S.open.indexOf(n);S.open.splice(i,1);
  if(S.active===n)S.active=S.open[Math.min(i,S.open.length-1)]||null;
  load();
}
const isWide=()=>matchMedia('(min-width:720px)').matches;
function syncMenu(){
  const m=$('#menu'),open=isWide()?!document.body.classList.contains('noside'):document.body.classList.contains('o');
  m.setAttribute('aria-label',isWide()?(open?'Hide project files':'Show project files'):'Open project files');
  m.setAttribute('aria-expanded',open?'true':'false');
  const rp=$('#rproj');
  if(rp){rp.classList.toggle('on',open);rp.setAttribute('aria-expanded',open?'true':'false')}
}
function drawer(o){
  if(isWide()){
    if(o)document.body.classList.remove('noside');
    tree();
    return;
  }
  document.body.classList.toggle('o',!!o);syncMenu();if(o)tree();
}
function toggleSidebar(){
  if(isWide()){
    document.body.classList.toggle('noside');syncMenu();
    if(!document.body.classList.contains('noside'))tree();
  }else drawer(document.body.classList.contains('o')?0:1);
}
$('#hdr-menu').onclick = () => toggleSidebar();
$('#scrim').onclick = () => drawer(0);
$('#hdrMore').onclick = () => openPalette();
$('#hdrProjSwitch').onclick = () => toggleHdrProjSwitch();
$('#hdrFind').onclick = () => openFindFiles(false);
$('#hdrRun').onclick = () => {
  if (S.active && kind(S.active) === 'html') {
    runDropdownOpen = !runDropdownOpen;
    $('#runBtnMain').setAttribute('aria-expanded', runDropdownOpen);
    $('#runDropdown').classList.toggle('show', runDropdownOpen);
  } else {
    run();
  }
};
matchMedia('(min-width:720px)').addEventListener('change', () => {
  document.body.classList.remove('o');
  syncMenu();
  tree();
});

// ---- folder picker + folder lifecycle ----
async function pickFolder(){
  drawer(0);
  if(!Capacitor.isNativePlatform()){toast('Opening folders needs the Android app');return}
  try{
    if(S.active!=null)await wr(S.active);
    const r=await Folder.pick();
    await mount(r);
    load();
  }catch(e){
    if(!/cancel/i.test(e&&e.message||''))toast('Could not open folder');
  }
}
async function closeFolder(){
  if(S.active!=null)await wr(S.active);
  drawer(0);
  try{await Folder.forget()}catch(e){}
  resetWorkspace();
  load();
}
$('#of').onclick=pickFolder;$('#of2').onclick=pickFolder;
$('#clf').onclick=()=>sheet('Close folder?',[{label:'Close folder',danger:true,run:closeFolder}]);

// ---- new project ----
let npSel='html',npBusy=false;
const tplOf=id=>TEMPLATES.find(t=>t.id===id)||TEMPLATES[0];

function tplRows(){
  const l=$('#npt');l.innerHTML='';let group='';
  for(const t of TEMPLATES){
    if(t.group!==group){
      group=t.group;
      const h=document.createElement('div');h.className='npgroup';h.textContent=group;l.appendChild(h);
    }
    const b=document.createElement('button');
    b.type='button';b.className='tpl'+(t.id===npSel?' on':'');b.dataset.id=t.id;
    b.innerHTML=icon(t.main);
    const info=document.createElement('span');info.className='tinfo';
    const nm=document.createElement('b');nm.textContent=t.name;
    const ds=document.createElement('span');ds.textContent=t.desc;
    info.append(nm,ds);
    const count=Object.keys(t.files).length+(t.files['README.md']?0:1);
    const cf=document.createElement('span');cf.className='tfiles';cf.textContent=count+(count===1?' file':' files');
    b.append(info,cf);
    b.onclick=()=>pickTpl(t.id);
    l.appendChild(b);
  }
}

function pickTpl(id){
  if(npBusy)return;
  const prev=tplOf(npSel),next=tplOf(id),inp=$('#npn');
  const v=inp.value.trim();
  if(!v||v===suggestName(prev))inp.value=suggestName(next);
  npSel=id;
  for(const b of $('#npt').querySelectorAll('.tpl'))b.classList.toggle('on',b.dataset.id===id);
  $('#npc').textContent='Create '+next.name;
}

function openNewProject(){
  if(V.mode!=='folder'){toast('Open a folder first');return}
  drawer(0);
  npSel='html';
  $('#nps').textContent=V.root.name;
  $('#npn').value=suggestName(tplOf(npSel));
  tplRows();
  $('#npc').textContent='Create '+tplOf(npSel).name;
  $('#npn').disabled=false;
  $('#np').hidden=false;
  setTimeout(()=>{const i=$('#npn');i.focus();i.select()},40);
}

function closeNewProject(){
  $('#np').hidden=true;
  $('#npn').blur();
}

async function writeProjectFile(base,rel,data){
  const segs=rel.split('/');let parent=base;
  for(const d of segs.slice(0,-1)){
    let n=V.nodes[npath(parent,d)];
    if(!n){
      const r=await Folder.create({parentId:V.nodes[parent].id,name:d,dir:true});
      n=addNode(parent,r);
    }
    if(!n.dir)throw new Error('Not a folder');
    parent=n.path;
  }
  const fileName=segs[segs.length-1],path=npath(parent,fileName);
  if(V.nodes[path])throw new Error('Already exists');
  const r=await Folder.create({parentId:V.nodes[parent].id,name:fileName,dir:false});
  const node=addNode(parent,r);
  const w=await Folder.write({id:node.id,data});
  node.size=w.size||0;node.mtime=w.mtime||0;
  return node;
}

async function createProject(){
  if(npBusy)return;
  if(V.mode!=='folder'){closeNewProject();toast('Open a folder first');return}
  const name=$('#npn').value.trim().replace(/[\/\\]/g,'').trim();
  if(!name||name==='.'||name==='..'){toast('Enter a project name');$('#npn').focus();return}
  const tpl=tplOf(npSel);
  npBusy=true;
  const btn=$('#npc');btn.disabled=true;btn.textContent='Creating…';
  try{
    await refresh('');
    if(V.nodes[npath('',name)]){toast('"'+name+'" already exists');return}
    const r=await Folder.create({parentId:V.nodes[''].id,name,dir:true});
    const folder=addNode('',r);
    folder.expanded=true;
    const files=templateFiles(tpl,name);
    const paths=Object.keys(files).sort((a,b)=>a.split('/').length-b.split('/').length);
    for(const path of paths)await writeProjectFile(folder.path,path,files[path]);
    // Re-read the project from disk so ids, sizes and names match the provider.
    for(const k in V.nodes)if(V.nodes[k].dir)V.nodes[k].loaded=false;
    await loadKids('');
    V.nodes[folder.path].expanded=true;
    await loadKids(folder.path);
    tree();savePref();
    await openF(npath(folder.path,tpl.main));
    closeNewProject();drawer(0);
    toast('Created '+tpl.name.toLowerCase());
  }catch(e){
    toast('Could not create project');
  }finally{
    npBusy=false;btn.disabled=false;btn.textContent='Create '+tpl.name;
  }
}

$('#npb').onclick=openNewProject;
$('#npx').onclick=closeNewProject;
$('#npc').onclick=createProject;
$('#npn').onkeydown=e=>{
  if(e.key==='Enter'){e.preventDefault();createProject()}
  else if(e.key==='Escape')closeNewProject();
};

// ---- file/folder actions ----
function sheet(title,items){
  $('#st').textContent=title;
  const b=$('#si');b.innerHTML='';
  for(const it of items){
    const x=document.createElement('button');x.textContent=it.label;
    if(it.danger)x.className='dgr';
    x.onclick=()=>{closeSheet();if(it.run)it.run()};
    b.appendChild(x);
  }
  $('#ss').hidden=false;$('#sh').hidden=false;
}
function closeSheet(){$('#ss').hidden=true;$('#sh').hidden=true}
$('#ss').onclick=closeSheet;

function prompt2(title,value){
  return new Promise(res=>{
    const m=$('#md');m.hidden=false;$('#mt').textContent=title;
    const i=$('#mi');i.value=value||'';
    const ok=$('#mo'),no=$('#mc');
    const done=v=>{m.hidden=true;ok.onclick=no.onclick=null;i.onkeydown=null;res(v)};
    ok.onclick=()=>done(i.value.trim()||null);
    no.onclick=()=>done(null);
    i.onkeydown=e=>{if(e.key==='Enter'){e.preventDefault();ok.click()}if(e.key==='Escape')no.click()};
    i.focus();i.select();
  });
}

function nodeSheet(n){
  const items=[];
  if(n.dir&&n.path!==''){
    items.push({label:'New file here',run:()=>newHere(n.path,false)});
    items.push({label:'New folder here',run:()=>newHere(n.path,true)});
  }else if(n.dir){
    items.push({label:'New file at root',run:()=>newHere('',false)});
    items.push({label:'New folder at root',run:()=>newHere('',true)});
  }
  items.push({label:'Rename',run:()=>renNode(n)});
  if(n.path!=='')items.push({label:'Move to…',run:()=>moveSheet(n)});
  if(n.path!=='')items.push({label:'Delete',danger:true,run:()=>delSheet(n)});
  sheet(n.name,items);
}

async function newHere(parent,dir){
  const v=await prompt2(dir?'New folder':'New file',dir?'untitled':'untitled.js');
  if(!v)return;
  const name=v.replace(/[\/\\]/g,'');
  try{
    const r=await F.create(parent,name,dir);
    addNode(parent,r);
    if(V.nodes[parent])V.nodes[parent].expanded=true;
    await refresh(parent);
    tree();
    if(!dir)await openF(npath(parent,r.name||name));
  }catch(e){toast('Could not create '+name)}
}

async function renNode(n){
  const v=await prompt2('Rename '+n.name,n.name);
  if(!v||v===n.name)return;
  const name=v.replace(/[\/\\]/g,'');
  const wasDir=n.dir;
  try{
    const r=await Folder.rename({id:n.id,name});
    n.name=r.name||name;
    if(r.id)n.id=r.id;
  }catch(e){toast('Rename failed');return}
  const old=n.path,neu=npath(n.parent,n.name);
  repath(old,neu);
  await refresh(n.parent);
  if(wasDir)await rebase(neu);
  load();
}

// SAF ids include the path, so after a folder is renamed or moved every descendant id
// is stale. Drop them and rebuild the ones the open tabs need.
async function rebase(path){
  const expanded=Object.keys(V.nodes).filter(k=>k.startsWith(path+'/')&&V.nodes[k].dir&&V.nodes[k].expanded);
  for(const k in V.nodes)if(k.startsWith(path+'/'))delete V.nodes[k];
  const n=V.nodes[path];if(n){n.loaded=false;n.expanded=true}
  try{await loadKids(path)}catch(e){}
  for(const e of expanded){
    try{const en=await ensurePath(e);if(en&&en.dir){en.expanded=true;await loadKids(e)}}catch(err){}
  }
  for(const p of S.open){try{await ensurePath(p)}catch(e){}}
}

function repath(oldP,newP){
  // Keep the live editor state with the file when its path changes; the cached
  // state can otherwise still be the empty document from when it was opened.
  clearTimeout(tmr);invalidateIndex();
  if(cur!=null&&S.files[cur]!==undefined){cache[cur]=view.state;S.files[cur]=view.state.doc.toString()}
  const fix=k=>k===oldP?newP:k.startsWith(oldP+'/')?newP+k.slice(oldP.length):k;
  const nodes={};
  for(const k in V.nodes){
    const n=V.nodes[k];
    if(k==='' ){nodes['']=n;continue}
    if(k===oldP||k.startsWith(oldP+'/')){
      n.path=fix(k);n.parent=k===oldP?dirOf(newP):fix(n.parent);nodes[n.path]=n;
    }else nodes[k]=n;
  }
  V.nodes=nodes;
  const files={};for(const k in S.files)files[fix(k)]=S.files[k];S.files=files;
  S.open=S.open.map(fix);S.active=S.active==null?null:fix(S.active);
  const c={};for(const k in cache)c[fix(k)]=cache[k];cache=c;
  // A new extension needs a fresh state so the right language mode is loaded.
  if(kind(base(oldP))!==kind(base(newP)))delete cache[newP];
  const st={};for(const k in V.stats)st[fix(k)]=V.stats[k];V.stats=st;
  V.dirty=new Set([...V.dirty].map(fix));
  if(S.active!=null&&V.dirty.has(S.active))sv();
}

function delSheet(n){
  sheet('Delete "'+n.name+'"?',[
    {label:n.dir?'Delete folder and contents':'Delete',danger:true,run:()=>delNode(n)},
    {label:'Cancel'}
  ]);
}
async function delNode(n){
  try{await rmNode(n)}
  catch(e){toast('Delete failed');return}
  if(V.nodes[n.parent])V.nodes[n.parent].loaded=false;
  await refresh(n.parent);
  load();
}
async function rmNode(n){
  if(n.dir)await loadKids(n.path);
  for(const k of kidsOf(n.path))await rmNode(k);
  await F.remove(n);
  await detach(n.path);
}
async function detach(path){
  invalidateIndex();
  const drop=k=>k===path||k.startsWith(path+'/');
  for(const k in V.nodes)if(drop(k))delete V.nodes[k];
  for(const k in S.files)if(drop(k))delete S.files[k];
  for(const k in cache)if(drop(k))delete cache[k];
  for(const k of [...V.dirty])if(drop(k))V.dirty.delete(k);
  for(const k in V.stats)if(drop(k))delete V.stats[k];
  S.open=S.open.filter(k=>!drop(k));
  if(S.active&&drop(S.active))S.active=S.open[S.open.length-1]||null;
}

function moveSheet(n){
  const dirs=Object.values(V.nodes).filter(d=>d.dir&&!d.path.startsWith(n.path+'/')&&d.path!==n.path);
  if(!dirs.length){toast('No other folder');return}
  dirs.sort((a,b)=>a.path.localeCompare(b.path));
  sheet('Move "'+n.name+'" to…',dirs.map(d=>({
    label:d.path?d.path.replace(/\//g,' / '):'(root)',
    run:()=>doMove(n,d.path)
  })));
}
async function doMove(n,dest){
  const oldPath=n.path,newPath=npath(dest,n.name);
  try{
    await loadKids(dest);
    let moved=true;
    try{await Folder.move({id:n.id,srcParentId:V.nodes[n.parent].id,targetParentId:V.nodes[dest].id})}
    catch(e){moved=false}
    if(!moved){
      await copyNode(n,dest,n.name);
      await delNode(n);
      toast('Moved (copy + delete)');
      return;
    }
    repath(oldPath,newPath);
    await refresh(dest);
    if(n.dir)await rebase(newPath);
    load();
  }catch(e){toast('Move failed')}
}
async function copyNode(n,destParent,name){
  if(n.dir){
    const r=await Folder.create({parentId:V.nodes[destParent].id,name,dir:true});
    const dest=npath(destParent,r.name||name);
    await refresh(destParent);
    await loadKids(n.path);
    for(const k of kidsOf(n.path))await copyNode(k,dest,k.name);
  }else{
    const d=(await Folder.read({id:n.id})).data;
    const r=await Folder.create({parentId:V.nodes[destParent].id,name,dir:false});
    await Folder.write({id:r.id,data:d});
  }
}

// ---- new file via drawer input ----
$('#nb').onclick=()=>{const i=$('#nf');i.hidden=false;i.value='';i.focus()};
$('#nf').onkeydown=async e=>{
  if(e.key!=='Enter')return;
  const name=e.target.value.trim().replace(/[\/\\]/g,'');if(!name)return;
  e.target.hidden=true;
  try{
    const path=npath('',name);
    if(V.nodes[path]){await openF(path)}
    else{
      const r=await F.create('',name,false);
      addNode('',r);
      await refresh('');
      await openF(npath('',r.name||name));
    }
    drawer(0);
  }catch(err){toast('Could not create file')}
};
$('#nfd').onclick=()=>newHere('',true);

// ---- import / export ----
$('#ib').onclick=()=>$('#if').click();
$('#if').onchange=async e=>{
  const fs=[...e.target.files];let first=null;
  for(const f of fs){
    const data=await f.text();
    try{
      let p;
      const existing=V.nodes[npath('',f.name)];
      if(existing&&!existing.dir)p=existing.path;
      else p=addNode('',await F.create('',f.name,false)).path;
      S.files[p]=data;await F.write(p,data);V.dirty.delete(p);
      await refresh('');
      first=first||p;
    }catch(err){toast('Import failed for '+f.name)}
  }
  e.target.value='';invalidateIndex();
  if(first){await openF(first);drawer(0)}else tree();
};

$('#sb').onclick=async()=>{
  const n=S.active;if(!n)return;
  const text=docText(n);S.files[n]=text;
  try{
    const name=base(n);
    await Filesystem.writeFile({path:name,data:text,directory:Directory.Cache,encoding:ENC});
    const {uri}=await Filesystem.getUri({path:name,directory:Directory.Cache});
    await Share.share({title:name,files:[uri]});
  }catch(e){
    const a=document.createElement('a');a.href=URL.createObjectURL(new Blob([text]));a.download=base(n);a.click();
  }
};

const b64=u=>{let s='';for(let i=0;i<u.length;i+=0x8000)s+=String.fromCharCode.apply(null,u.subarray(i,i+0x8000));return btoa(s)};
$('#ezb').onclick=exportZip;
async function exportZip(){
  drawer(0);
  try{
    const files={};
    const walk=async p=>{
      for(const k of await loadKids(p)){
        if(k.dir)await walk(k.path);
        else files[k.path]=strToU8(await F.read(k.path));
      }
    };
    await walk('');
    const names=Object.keys(files);
    if(!names.length){toast('Nothing to export');return}
    const z=zipSync(files,{level:6});
    await Filesystem.writeFile({path:'pocket-project.zip',data:b64(z),directory:Directory.Cache,recursive:true});
    const {uri}=await Filesystem.getUri({path:'pocket-project.zip',directory:Directory.Cache});
    await Share.share({title:'pocket-project.zip',files:[uri]});
  }catch(e){toast('Export failed')}
}
$('#izb').onclick=()=>$('#iz').click();
$('#iz').onchange=async e=>{
  const f=e.target.files[0];e.target.value='';if(!f)return;
  try{
    const entries=unzipSync(new Uint8Array(await f.arrayBuffer()));
    for(const p of Object.keys(entries)){
      if(p.endsWith('/')||p.startsWith('__MACOSX'))continue;
      const u=entries[p];
      const segs=p.split('/').filter(Boolean);
      if(segs.some(s=>s==='..'||s==='.'))continue;
      let parent='';
      for(const d of segs.slice(0,-1)){
        const dp=npath(parent,d),ex=V.nodes[dp];
        if(ex&&ex.dir){parent=dp;continue}
        const r=await F.create(parent,d,true);
        addNode(parent,r);
        parent=npath(parent,r.name||d);
      }
      const name=segs[segs.length-1],path=npath(parent,name);
      const ex=V.nodes[path];
      if(ex&&!ex.dir){S.files[path]=strFromU8(u);await F.write(path,S.files[path]);V.dirty.delete(path)}
      else{
        const r=await F.create(parent,name,false);
        addNode(parent,r);
        const q=npath(parent,r.name||name);S.files[q]=strFromU8(u);await F.write(q,S.files[q]);V.dirty.delete(q);
      }
    }
    invalidateIndex();
    for(const k in V.nodes)if(V.nodes[k].dir)V.nodes[k].loaded=false;
    await loadKids('');
    tree();toast('Imported zip');
  }catch(err){toast('Import failed')}
};

// ---- Swing (.java) importer ----
$('#iswb').onclick=()=>$('#isw').click();
$('#isw').onchange=async e=>{
  const files=[...e.target.files];e.target.value='';if(!files.length)return;
  if(V.mode!=='folder'){toast('Open a folder first');return}
  let imported=0,skipped=0,comps=0,acts=0;
  for(const f of files){
    try{
      const javaText=await f.text();
      const cls=base(f.name).replace(/\.java$/i,'')||'Main';
      const res=convertJavaToForm(javaText,cls);
      if(!res.ok){skipped++;continue}
      const jsonText=serializeForm(res.form,res.form.className);
      const fname=cls+'.form.json';
      const path=npath('',fname);
      if(V.nodes[path]){skipped++;continue}
      const r=await Folder.create({parentId:V.nodes[''].id,name:fname,dir:false});
      addNode('',r);
      S.files[path]=jsonText;V.dirty.delete(path);
      await F.write(path,jsonText);
      // Generate the .java file too
      try{await saveSwingModel(res.form,path)}catch(e){}
      imported++;
      comps+=res.report.componentsImported;
      acts+=res.report.actionsImported;
      if(res.report.actionsSkipped)skipped+=res.report.actionsSkipped;
    }catch(err){skipped++}
  }
  invalidateIndex();try{await refresh('')}catch(e){}
  tree();
  if(imported){
    toast(imported+' file'+(imported!==1?'s':'')+' imported · '+comps+' components, '+acts+' actions'+(skipped?' · '+skipped+' skipped':''));
  }else{
    toast('No files imported');
  }
};

// ---- external changes ----
async function checkDisk(){
  if(V.mode!=='folder'||!S.active)return;
  let st;try{st=await F.stat(S.active)}catch(e){return}
  const old=V.stats[S.active];if(!st||!old)return;
  if(st.mtime===old.mtime&&st.size===old.size)return;
  if(V.dirty.has(S.active))banner('Changed on disk. Reload and lose your edits?','Reload',()=>reloadDisk(S.active));
  else await reloadDisk(S.active);
}
async function reloadDisk(path){
  try{
    invalidateIndex();
    const d=await F.read(path);
    const wasActive=S.active===path;
    S.files[path]=d;delete cache[path];
    if(wasActive){cur=null;load()}else tabs();
    toast('Reloaded '+base(path));
  }catch(e){}
}
document.addEventListener('visibilitychange',()=>{if(!document.hidden)checkDisk()});

// ---- theme ----
$('#tg').onclick=()=>{
  const r=document.documentElement,c=r.dataset.theme||(matchMedia('(prefers-color-scheme: dark)').matches?'dark':'light');
  r.dataset.theme=c==='dark'?'light':'dark';
  try{localStorage.setItem('pocketcode1t',r.dataset.theme)}catch(e){}
};
try{const th=localStorage.getItem('pocketcode1t');if(th)document.documentElement.dataset.theme=th}catch(e){}

// ---- key bar ----
const K=[['⚡'],['Tab','  '],['(','()',1],[')',')'],['{','{}',1],['}','}'],['[','[]',1],[']',']'],['<','<'],['>','>'],['"','""',1],["'","''",1],[';',';'],['=','='],['/','/'],['//'],['↶'],['↷']];
const kbAll=K.map(k=>k[0]);
const KBK='pc6';
let kbStore={};
try{const o=JSON.parse(localStorage.getItem(KBK)||'{}');if(o&&typeof o==='object'&&!Array.isArray(o))kbStore=o}catch(e){}
const kbGet=k=>{
  const a=kbStore[k];
  if(!Array.isArray(a))return kbAll.slice();
  return kbAll.filter(x=>a.includes(x));
};
const kbSave=()=>{try{localStorage.setItem(KBK,JSON.stringify(kbStore))}catch(e){}};
const kbKinds=Object.keys(LG);
const kbAria=l=>l==='⚡'?'Shortcuts':l==='↶'?'Undo':l==='↷'?'Redo':l==='//'?'Toggle comment':l==='Tab'?'Tab key':'Insert '+l;
function renderKeys(){
  const box=$('#keys');box.innerHTML='';
  const list=kbGet(kind(S.active));
  box.hidden=!S.active||!list.length||!!(designer&&designer.isActive());
  for(const l of list){
    const def=K.find(k=>k[0]===l);if(!def)continue;
    const [,s,b]=def;
    const e=document.createElement('button');e.type='button';e.textContent=l;
    e.setAttribute('aria-label',kbAria(l));
    e.onclick=()=>{
      if(l==='⚡'){shortcuts();return}
      if(!S.active)return;
      if(l==='↶'){view.focus();undo(view)}
      else if(l==='↷'){view.focus();redo(view)}
      else if(l==='//'){view.focus();toggleComment(view)}
      else if(!(l==='Tab'&&accept(view)))ins(s,b);
    };
    box.appendChild(e);
  }
}
$('#keys').onpointerdown=e=>e.preventDefault();
let kbLang='txt',kbBack=false;
function renderKB(){
  $('#kbl').textContent=LG[kbLang]||LG.txt;
  $('#kbsel').value=kbLang;
  const on=kbGet(kbLang),box=$('#kbchips');box.innerHTML='';
  for(const l of kbAll){
    const b=document.createElement('button');b.type='button';b.className='kbchip'+(on.includes(l)?' on':'');
    b.textContent=l;b.setAttribute('aria-pressed',on.includes(l)?'true':'false');
    b.setAttribute('aria-label',(on.includes(l)?'Hide ':'Show ')+kbAria(l));
    b.onclick=()=>{
      const cur=kbGet(kbLang);
      const next=cur.includes(l)?cur.filter(x=>x!==l):[...cur,l];
      kbStore[kbLang]=kbAll.filter(x=>next.includes(x));kbSave();
      renderKB();renderKeys();
    };
    box.appendChild(b);
  }
}
function openKeyBar(back){
  drawer(0);kbBack=!!back;
  $('#es').hidden=true;
  kbLang=S.active!=null?kind(S.active):'txt';
  const sel=$('#kbsel');sel.innerHTML='';
  for(const k of kbKinds){const o=document.createElement('option');o.value=k;o.textContent=LG[k];sel.appendChild(o)}
  $('#kb').hidden=false;renderKB();
}
function closeKeyBar(){
  $('#kb').hidden=true;
  if(kbBack){syncSettings();$('#es').hidden=false}
}
$('#kbb').onclick=()=>openKeyBar(true);
$('#kbx').onclick=closeKeyBar;
$('#kbsel').onchange=()=>{kbLang=$('#kbsel').value;renderKB()};
$('#kbrst').onclick=()=>{delete kbStore[kbLang];kbSave();renderKB();renderKeys()};

// ---- command palette ----
const modName=/Mac|iPhone|iPad/.test(navigator.platform||'')?'⌘':'Ctrl';
let cpCommands=[],cpHits=[],cpSel=0,cpRows=[];
function paletteCommands(){
  const list=[];
  const folder=V.mode==='folder',file=folder&&S.active!=null;
  if(file){
    list.push(
      {label:'Save',hint:modName+'+S',run:saveNow},
      {label:'Close tab',hint:modName+'+W',run:()=>{if(S.active!=null)closeF(S.active)}},
      {label:'Find in file…',hint:modName+'+F',run:findOpen},
      {label:'Go to line…',hint:modName+'+G',run:goLine},
      {label:'Run file',run:()=>$('#runb').click()},
      {label:'Share current file…',run:()=>$('#sb').click()}
    );
    if(kind(S.active)==='java')list.push({label:'Design UI',keywords:'swing form windowbuilder designer gui',run:designerAction});
    if(kind(S.active)==='form'&&!rawForms.has(S.active)){
      list.push(
        {label:'Preview form',keywords:'run swing play',run:()=>designer&&designer.preview()},
        {label:'Design form',keywords:'swing edit layout',run:()=>designer&&designer.setMode('design')},
        {label:'Open generated Java',keywords:'code source swing',run:()=>$('#djava').click()}
      );
    }
  }
  if(!folder){
    list.push({label:'Open folder…',run:pickFolder});
  }else{
    list.push(
      {label:'New file',keywords:'create',run:()=>$('#nb').click()},
      {label:'New folder…',keywords:'create directory',run:()=>newHere('',true)},
      {label:'New project…',keywords:'template create',run:openNewProject},
      {label:'Go to file…',hint:modName+'+P',keywords:'quick open jump',run:quickOpen},
      {label:'Find in files…',hint:modName+'+Shift+F',keywords:'search workspace',run:()=>openFindFiles(false)},
      {label:'Replace in files…',hint:modName+'+Shift+H',keywords:'search workspace',run:()=>openFindFiles(true)},
      {label:'Import files…',run:()=>$('#ib').click()},
      {label:'Import zip…',run:()=>$('#izb').click()},
      {label:'Export zip…',run:exportZip},
      {label:'Close folder',danger:true,run:()=>$('#clf').click()}
    );
  }
  list.push(
    {label:'Toggle project sidebar',hint:modName+'+B',run:toggleSidebar},
    {label:'Shortcuts…',keywords:'snippets abbreviations',run:shortcuts},
    {label:'Editor settings…',keywords:'font wrap line numbers',run:openSettings},
    {label:'Key bar settings…',keywords:'keyboard symbols',run:()=>openKeyBar(false)},
    {label:'Switch theme',keywords:'dark light',run:()=>$('#tg').click()}
  );
  if(folder)list.push({label:'Open folder…',run:pickFolder});
  return list;
}
function renderPalette(){
  const q=$('#cpq').value.trim().toLowerCase();
  cpHits=cpCommands.filter(c=>!q||(c.label+' '+(c.keywords||'')).toLowerCase().includes(q));
  if(cpSel>=cpHits.length)cpSel=Math.max(0,cpHits.length-1);
  const box=$('#cpl');box.innerHTML='';cpRows=[];
  if(!cpHits.length){box.textContent='No matching commands';return}
  cpHits.forEach((c,i)=>{
    const r=document.createElement('div');
    r.className='cprow'+(i===cpSel?' on':'');r.setAttribute('role','option');
    r.setAttribute('aria-selected',i===cpSel?'true':'false');r.tabIndex=-1;
    const s=document.createElement('span');s.textContent=c.label;r.appendChild(s);
    if(c.hint){const k=document.createElement('kbd');k.textContent=c.hint;r.appendChild(k)}
    r.onclick=()=>runPalette(c);
    r.onmouseenter=()=>{if(cpSel!==i){cpSel=i;markPalette()}};
    box.appendChild(r);cpRows.push(r);
  });
}
function markPalette(){
  cpRows.forEach((r,i)=>{r.classList.toggle('on',i===cpSel);r.setAttribute('aria-selected',i===cpSel?'true':'false')});
  if(cpRows[cpSel])cpRows[cpSel].scrollIntoView({block:'nearest'});
}
function movePalette(d){
  if(!cpHits.length)return;
  cpSel=(cpSel+d+cpHits.length)%cpHits.length;markPalette();
}
function openPalette(){
  drawer(0);
  cpCommands=paletteCommands();cpSel=0;
  $('#cpq').value='';$('#cp').hidden=false;renderPalette();
  setTimeout(()=>$('#cpq').focus(),40);
}
function closePalette(){ $('#cp').hidden=true;cpHits=[];cpRows=[];$('#cpq').blur(); }
function runPalette(c){ if(!c)return; closePalette();c.run(); }
$('#cpb').onclick=openPalette;$('#cpx').onclick=closePalette;
$('#cpq').oninput=()=>{cpSel=0;renderPalette()};
$('#cpq').onkeydown=e=>{
  if(e.key==='ArrowDown'){e.preventDefault();movePalette(1)}
  else if(e.key==='ArrowUp'){e.preventDefault();movePalette(-1)}
  else if(e.key==='Enter'){e.preventDefault();runPalette(cpHits[cpSel])}
  else if(e.key==='Escape'){e.preventDefault();e.stopPropagation();closePalette()}
};

// ---- shortcuts panel ----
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

// ---- find & replace ----
const matchCase=()=>$('#fm').getAttribute('aria-pressed')==='true';
const isRegex=()=>$('#fre').getAttribute('aria-pressed')==='true';
const query=()=>new SearchQuery({search:$('#fq').value,replace:$('#fz').value,caseSensitive:matchCase(),regexp:isRegex()});
function findOpen(){$('#fd').hidden=false;$('#fq').focus();$('#fq').select()}
function closeFind(){
  $('#fd').hidden=true;
  if(S.active)view.dispatch({effects:setSearchQuery.of(new SearchQuery({search:''}))});
}
function find(d){
  const q=$('#fq').value;if(!q||!S.active){
    $('#fc').textContent='';
    if(S.active)view.dispatch({effects:setSearchQuery.of(new SearchQuery({search:''}))});
    return;
  }
  view.dispatch({effects:setSearchQuery.of(query())});
  const hay=docText(S.active),cs=matchCase(),re=isRegex();
  let n=0;
  if(re){
    try{
      const flags=cs?'g':'gi';
      const rx=new RegExp(q,flags);
      let m;while((m=rx.exec(hay))!==null){n++;rx.lastIndex=m.index+1}
    }catch(e){$('#fc').textContent='Invalid regex';return}
  }else{
    const H=cs?hay:hay.toLowerCase(),N=cs?q:q.toLowerCase();
    let i=0;while((i=H.indexOf(N,i))!==-1){n++;i+=N.length}
  }
  $('#fc').textContent=n?n+' found':'No results';
  if(n&&d)(d>0?findNext:findPrevious)(view);
}
function nextMatch(state,from){
  const q=getSearchQuery(state);if(!q||!q.valid)return null;
  let m=q.getCursor(state,from).next();
  if(m.done&&from>0)m=q.getCursor(state,0).next();
  return m.done?null:m.value;
}
function replaceOne(){
  if(!S.active||!$('#fq').value)return;
  view.dispatch({effects:setSearchQuery.of(query())});
  const sel=view.state.selection.main,m=nextMatch(view.state,sel.from);
  // A press with the cursor on a match replaces it; otherwise jump to the next
  // match (wrapping) and replace that, so one press always changes something.
  if(m&&(m.from!==sel.from||m.to!==sel.to))view.dispatch({selection:{anchor:m.from,head:m.to}});
  replaceNext(view);find(0);
}
function replaceEvery(){
  if(!S.active||!$('#fq').value)return;
  view.dispatch({effects:setSearchQuery.of(query())});
  replaceAll(view);find(0);
}
$('#findb').onclick=findOpen;
$('#fx').onclick=closeFind;
$('#fq').oninput=()=>find(0);
$('#fq').onkeydown=e=>{if(e.key==='Enter'){e.preventDefault();find(e.shiftKey?-1:1)}if(e.key==='Escape')closeFind()};
$('#fz').onkeydown=e=>{if(e.key==='Enter'){e.preventDefault();replaceOne()}if(e.key==='Escape')closeFind()};
$('#fn').onclick=()=>find(1);$('#fp').onclick=()=>find(-1);
$('#fm').onclick=()=>{$('#fm').setAttribute('aria-pressed',matchCase()?'false':'true');find(0)};
$('#fre').onclick=()=>{$('#fre').setAttribute('aria-pressed',isRegex()?'false':'true');find(0)};
$('#fr1').onclick=replaceOne;$('#fra').onclick=replaceEvery;

function goLine(){
  if(!S.active)return;
  const cur=view.state.doc.lineAt(view.state.selection.main.head).number;
  prompt2('Go to line (1–'+view.state.doc.lines+')',String(cur)).then(v=>{
    if(!v)return;
    const n=Math.max(1,Math.min(view.state.doc.lines,parseInt(v,10)||1));
    const l=view.state.doc.line(n);
    view.dispatch({selection:{anchor:l.from},scrollIntoView:true});view.focus();
  });
}
$('#glb').onclick=()=>{drawer(0);goLine()};

// ---- editor settings ----
function syncSettings(){
  $('#fsv').textContent=ED.font;
  [...document.querySelectorAll('#tabseg button')].forEach(b=>b.classList.toggle('on',+b.dataset.tab===ED.tab));
  $('#sw').checked=ED.wrap;
  $('#sn').checked=ED.gut;
  $('#slt').checked=!!ED.big;
  $('#sob').checked=!!ED.openInBrowser;
}
function openSettings(){drawer(0);syncSettings();$('#es').hidden=false}
$('#edb').onclick=openSettings;$('#ex').onclick=()=>{$('#es').hidden=true};
$('#fminus').onclick=()=>{ED.font=Math.max(12,ED.font-1);applyED()};
$('#fplus').onclick=()=>{ED.font=Math.min(24,ED.font+1);applyED()};
[...document.querySelectorAll('#tabseg button')].forEach(b=>b.onclick=()=>{ED.tab=+b.dataset.tab;applyED()});
$('#sw').onchange=()=>{ED.wrap=$('#sw').checked;applyED()};
$('#sn').onchange=()=>{ED.gut=$('#sn').checked;applyED()};
$('#slt').onchange=()=>{ED.big=$('#slt').checked;applyED()};
$('#sob').onchange=()=>{ED.openInBrowser=$('#sob').checked;saveED();applyED()};

// ---- workspace index, quick open, find in files ----
const TOOL_DIRS=new Set(['.git','node_modules','.gradle','.idea','.venv','venv','__pycache__']);
const MAX_FILES=4000,MAX_SEARCH=600*1024,MAX_HITS=1000;
let qkAll=[],qkToken=0,ffToken=0,wsIndex=null,wsIndexAt=0;
function invalidateIndex(){wsIndex=null}
async function workspaceFiles(){
  if(wsIndex&&Date.now()-wsIndexAt<20000)return wsIndex;
  const out=[];
  const walk=async(id,path,depth)=>{
    if(out.length>=MAX_FILES)return;
    let files;try{files=(await Folder.list({id})).files}catch(e){return}
    for(const f of files){
      if(out.length>=MAX_FILES)return;
      const p=npath(path,f.name);
      if(f.dir){
        if(depth<24&&!TOOL_DIRS.has(f.name))await walk(f.id,p,depth+1);
      }else out.push({path:p,id:f.id,size:f.size||0});
    }
  };
  if(V.root)await walk(V.root.id,'',0);
  out.sort((a,b)=>a.path.localeCompare(b.path));
  wsIndex=out;wsIndexAt=Date.now();
  return out;
}
const readIndexed=f=>{
  if(f.path===S.active)return Promise.resolve(docText(f.path));
  if(f.path in S.files)return Promise.resolve(S.files[f.path]);
  return Folder.read({id:f.id}).then(r=>r.data);
};

function qkScore(path,q){
  const p=path.toLowerCase(),n=base(p);
  if(!q)return 0;
  if(n.startsWith(q))return 4;
  if(n.includes(q))return 3;
  if(p.includes(q))return 2;
  let i=0;
  for(const ch of p){if(ch===q[i])i++;if(i===q.length)return 1}
  return -1;
}
function renderQK(q){
  const box=$('#qkl');box.innerHTML='';
  const scored=[];
  for(const f of qkAll){
    const s=qkScore(f.path,q.trim().toLowerCase());
    if(s>=0)scored.push([s,f]);
  }
  scored.sort((a,b)=>b[0]-a[0]||a[1].path.length-b[1].path.length||a[1].path.localeCompare(b[1].path));
  if(!scored.length){box.textContent=qkAll.length?'No matching files':'No files in this workspace';return}
  for(const [,f] of scored.slice(0,200)){
    const r=document.createElement('div');r.className='qkrow';
    r.innerHTML=icon(base(f.path))+'<span class="nm"></span><span class="pt"></span>';
    r.children[1].textContent=base(f.path);
    r.children[2].textContent=dirOf(f.path);
    r.onclick=()=>{$('#qk').hidden=true;jumpTo(f,-1)};
    box.appendChild(r);
  }
}
async function quickOpen(){
  drawer(0);
  $('#qk').hidden=false;$('#qkq').value='';$('#qkl').innerHTML='';$('#qks').textContent='Loading…';
  const token=++qkToken;
  let all=[];try{all=await workspaceFiles()}catch(e){}
  if(token!==qkToken)return;
  qkAll=all;
  $('#qks').textContent=all.length>=MAX_FILES?all.length+'+ files':all.length+' files';
  renderQK($('#qkq').value);
  $('#qkq').focus();
}
function openFindFiles(replace){
  drawer(0);
  $('#ff').hidden=false;$('#ffl').innerHTML='';$('#ffs').textContent='';
  if(replace){$('#ffz').focus();$('#ffz').select()}
  else{$('#ffq').focus();$('#ffq').select()}
}
async function collectHits(q,cs,re){
  const hits=[];
  let skipped=0;
  let files=[];try{files=await workspaceFiles()}catch(e){}
  for(const f of files){
    if(f.size>MAX_SEARCH){skipped++;continue}
    let data;try{data=await readIndexed(f)}catch(e){continue}
    if(data.indexOf('\u0000')!==-1){skipped++;continue}
    let rx;if(re){try{rx=new RegExp(q,cs?'g':'gi')}catch(e){continue}}
    const hay=cs?data:data.toLowerCase();
    if(re){
      if(!rx.test(hay))continue;
      const lines=data.split('\n');
      for(let i=0;i<lines.length;i++){
        const line=lines[i];
        let m;while((m=rx.exec(line))!==null){
          hits.push({f,line:i+1,col:m.index,len:m[0].length,text:line});
          rx.lastIndex=m.index+1;
          if(hits.length>=MAX_HITS)break;
        }
        if(hits.length>=MAX_HITS)break;
      }
    }else{
      const needle=cs?q:q.toLowerCase();
      if(hay.indexOf(needle)===-1)continue;
      const lines=data.split('\n');
      for(let i=0;i<lines.length;i++){
        const line=lines[i],H=cs?line:line.toLowerCase();
        let at=0;
        while((at=H.indexOf(needle,at))!==-1){
          hits.push({f,line:i+1,col:at,len:q.length,text:line});
          at+=needle.length||1;
          if(hits.length>=MAX_HITS)break;
        }
        if(hits.length>=MAX_HITS)break;
      }
    }
    if(hits.length>=MAX_HITS)break;
  }
  return {hits,skipped,files:files.length};
}
const isRegexFF=()=>$('#ffre').getAttribute('aria-pressed')==='true';
async function runFindFiles(){
  const q=$('#ffq').value.trim();
  if(!q)return;
  const cs=$('#ffc').getAttribute('aria-pressed')==='true';
  const re=isRegexFF();
  const token=++ffToken;
  $('#ffl').innerHTML='';$('#ffs').textContent='Searching…';
  let res;try{res=await collectHits(q,cs,re)}catch(e){res={hits:[],skipped:0}}
  if(token!==ffToken)return;
  const hits=res.hits,nFiles=new Set(hits.map(h=>h.f.path)).size;
  $('#ffs').textContent=hits.length?(hits.length>=(MAX_HITS)?MAX_HITS+'+':hits.length)+' in '+nFiles+(nFiles===1?' file':' files')+(res.skipped?' · '+res.skipped+' skipped':''):'No results';
  renderFF(hits);
}
async function countAll(q,cs,re){
  const needle=cs?q:q.toLowerCase(),files=[];
  let total=0;
  let all=[];try{all=await workspaceFiles()}catch(e){}
  let rx;if(re){try{rx=new RegExp(q,cs?'g':'gi')}catch(e){return{total:0,files:[]}}}
  for(const f of all){
    if(f.size>MAX_SEARCH)continue;
    let data;try{data=await readIndexed(f)}catch(e){continue}
    if(data.indexOf('\u0000')!==-1)continue;
    const hay=cs?data:data.toLowerCase();
    let n=0,m;
    if(re){
      while((m=rx.exec(hay))!==null){n++;rx.lastIndex=m.index+1}
    }else{
      let at=0;while((at=hay.indexOf(needle,at))!==-1){n++;at+=needle.length||1}
    }
    if(n){total+=n;files.push(f)}
  }
  return {total,files};
}
function replaceText(data,q,repl,cs,re){
  if(re){
    try{
      const flags=cs?'g':'gi';
      const rx=new RegExp(q,flags);
      let n=0,out=data.replace(rx,()=>{n++;return repl});
      return {data:n?out:data,n};
    }catch(e){return{data,n:0}}
  }
  const needle=cs?q:q.toLowerCase(),hay=cs?data:data.toLowerCase();
  let out='',i=0,at,n=0;
  while((at=hay.indexOf(needle,i))!==-1){out+=data.slice(i,at)+repl;i=at+needle.length;n++}
  return {data:n?out+data.slice(i):data,n};
}
function replaceAllFiles(){
  const q=$('#ffq').value.trim(),repl=$('#ffz').value;
  if(!q)return;
  const cs=$('#ffc').getAttribute('aria-pressed')==='true';
  const re=isRegexFF();
  $('#ffs').textContent='Counting…';
  countAll(q,cs,re).then(c=>{
    if(!c.total){$('#ffs').textContent='No matches';toast('No matches to replace');return}
    const nf=c.files.length;
    $('#ffs').textContent=c.total+' matches in '+nf+(nf===1?' file':' files');
    sheet('Replace '+c.total+' '+(c.total===1?'match':'matches')+' in '+nf+(nf===1?' file':' files')+'?',[
      {label:'Replace all',danger:true,run:()=>doReplace(q,repl,cs,re,c.files)},
      {label:'Cancel'}
    ]);
  }).catch(()=>{$('#ffs').textContent='Search failed'});
}
async function doReplace(q,repl,cs,re,files){
  let n=0,bad=0;const changed=new Set();
  for(const f of files){
    try{
      const data=f.path===S.active?docText(f.path):(f.path in S.files?S.files[f.path]:await readIndexed(f));
      const out=replaceText(data,q,repl,cs,re);
      if(!out.n)continue;
      n+=out.n;changed.add(f.path);
      if(f.path in S.files){
        S.files[f.path]=out.data;delete cache[f.path];V.dirty.delete(f.path);
        await F.write(f.path,out.data);
      }else await Folder.write({id:f.id,data:out.data});
    }catch(e){bad++}
  }
  invalidateIndex();
  if(S.active!=null&&changed.has(S.active)){cur=null;load()}
  else{tabs();if(S.active!=null)savePref()}
  tabState();
  $('#ff').hidden=true;
  toast('Replaced '+n+' '+(n===1?'match':'matches')+(bad?' · '+bad+' failed':''));
}
function renderFF(hits){
  const box=$('#ffl');box.innerHTML='';
  if(!hits.length){box.textContent='No matches.';return}
  let cur=null,group=null;
  for(const h of hits){
    if(h.f.path!==cur){
      cur=h.f.path;
      group=document.createElement('div');
      const head=document.createElement('div');head.className='ffh';head.textContent=h.f.path;
      group.appendChild(head);box.appendChild(group);
    }
    const row=document.createElement('div');row.className='ffr';
    const ln=document.createElement('b');ln.textContent=h.line;
    const sn=document.createElement('span');
    const raw=h.text,start=Math.max(0,h.col-30),end=Math.min(raw.length,h.col+h.len+60);
    if(start>0)sn.appendChild(document.createTextNode('…'));
    sn.appendChild(document.createTextNode(raw.slice(start,h.col)));
    const mk=document.createElement('mark');mk.textContent=raw.slice(h.col,h.col+h.len);sn.appendChild(mk);
    sn.appendChild(document.createTextNode(raw.slice(h.col+h.len,end)));
    if(end<raw.length)sn.appendChild(document.createTextNode('…'));
    row.appendChild(ln);row.appendChild(sn);
    row.onclick=()=>{$('#ff').hidden=true;jumpTo(h.f,h.line,h.col,h.len)};
    group.appendChild(row);
  }
}
async function jumpTo(f,line,col,len){
  if(f.id&&!V.nodes[f.path])V.nodes[f.path]={id:f.id,name:base(f.path),path:f.path,parent:dirOf(f.path),dir:false,loaded:true,expanded:false,size:f.size||0,mtime:0};
  await openF(f.path);
  if(S.active!==f.path||line<1)return;
  const l=view.state.doc.line(Math.min(line,view.state.doc.lines));
  const from=l.from+Math.min(col||0,l.length),to=Math.min(l.to,from+(len||0));
  view.dispatch({selection:{anchor:from,head:to},scrollIntoView:true});
  view.focus();
}

$('#gfb').onclick=quickOpen;$('#qkx').onclick=()=>{$('#qk').hidden=true;qkToken++};
$('#qkq').oninput=()=>renderQK($('#qkq').value);
$('#qkq').onkeydown=e=>{
  if(e.key==='Escape'){$('#qk').hidden=true;qkToken++}
  if(e.key==='Enter'){e.preventDefault();const r=$('#qkl').querySelector('.qkrow');if(r)r.click()}
};
$('#ffb').onclick=()=>openFindFiles(false);$('#ffx').onclick=()=>{$('#ff').hidden=true;ffToken++};
$('#ffc').onclick=()=>{const b=$('#ffc');b.setAttribute('aria-pressed',b.getAttribute('aria-pressed')==='true'?'false':'true')};
$('#ffre').onclick=()=>{const b=$('#ffre');b.setAttribute('aria-pressed',b.getAttribute('aria-pressed')==='true'?'false':'true')};
$('#ffgo').onclick=runFindFiles;$('#ffra').onclick=replaceAllFiles;
$('#ffq').onkeydown=e=>{if(e.key==='Enter'){e.preventDefault();runFindFiles()}if(e.key==='Escape'){$('#ff').hidden=true;ffToken++}};
$('#ffz').onkeydown=e=>{if(e.key==='Enter'){e.preventDefault();replaceAllFiles()}if(e.key==='Escape'){$('#ff').hidden=true;ffToken++}};

// ---- Live Preview Server (VS Code Live Server style) ----
const LivePreview = (() => {
  let watchTimer = null;
  let fileHashes = new Map();
  let currentFile = null;
  let iframe = null;
  let isLive = false;
  let consoleLogs = [];
  let pendingReload = false;

  const hash = s => {
    let h = 0; for (let i = 0; i < s.length; i++) { h = Math.imul(31, h) + s.charCodeAt(i) | 0; }
    return h;
  };

  const computeHashes = async () => {
    const newHashes = new Map();
    for (const [path, content] of Object.entries(S.files)) {
      if (kind(path) === 'html' || kind(path) === 'js' || kind(path) === 'css') {
        newHashes.set(path, hash(content));
      }
    }
    return newHashes;
  };

  const checkChanges = async () => {
    if (!isLive || !currentFile) return;
    const newHashes = await computeHashes();
    for (const [path, h] of newHashes) {
      const old = fileHashes.get(path);
      if (old !== undefined && old !== h) {
        // File changed
        if (path === currentFile && kind(path) === 'html') {
          // HTML changed -> full reload
          reloadIframe();
        } else if (kind(path) === 'css') {
          // CSS changed -> hot swap
          hotSwapCSS(path);
        } else if (kind(path) === 'js' && isLinkedJS(path)) {
          // Linked JS changed -> full reload
          reloadIframe();
        }
      }
    }
    fileHashes = newHashes;
  };

  const isLinkedJS = (jsPath) => {
    if (!currentFile || kind(currentFile) !== 'html') return false;
    const html = S.files[currentFile] || '';
    const jsName = jsPath.split('/').pop();
    return html.includes(`src="${jsName}"`) || html.includes(`src="./${jsName}"`) || html.includes(`src="${jsPath}"`);
  };

  const hotSwapCSS = (cssPath) => {
    if (!iframe || !iframe.contentDocument) return;
    const cssContent = S.files[cssPath];
    if (!cssContent) return;
    const doc = iframe.contentDocument;
    // Find existing style/link for this CSS
    const existing = doc.querySelector(`style[data-live-css="${cssPath}"]`);
    if (existing) {
      existing.textContent = cssContent;
    } else {
      // Find link tag and replace with style
      const links = doc.querySelectorAll('link[rel="stylesheet"]');
      for (const link of links) {
        const href = link.getAttribute('href');
        if (href && (href === cssPath || href.endsWith('/' + cssPath))) {
          const style = doc.createElement('style');
          style.setAttribute('data-live-css', cssPath);
          style.textContent = cssContent;
          link.replaceWith(style);
          break;
        }
      }
    }
  };

  const reloadIframe = () => {
    if (!iframe || !currentFile) return;
    pendingReload = true;
    const html = buildHTML(currentFile);
    iframe.srcdoc = html;
  };

  const buildHTML = (htmlPath) => {
    const code = S.files[htmlPath] || '';
    return code
      .replace(/<link[^>]*href="([^"]+)"[^>]*>/g, (m, p) => {
        const s = refFile(p, htmlPath);
        return s !== null ? `<style data-live-css="${p}">${s}</style>` : m;
      })
      .replace(/<script[^>]*src="([^"]+)"[^>]*><\/script>/g, (m, p) => {
        const s = refFile(p, htmlPath);
        return s !== null ? `<script>${s}<\/script>` : m;
      });
  };

  const injectConsole = (doc) => {
    const originalLog = console.log;
    const originalError = console.error;
    const originalWarn = console.warn;
    const logFn = (level, ...args) => {
      const msg = args.map(a => typeof a === 'object' ? JSON.stringify(a) : String(a)).join(' ');
      consoleLogs.push({ level, msg, time: Date.now() });
      updateConsoleUI();
    };
    const consoleOverride = {
      log: (...args) => { originalLog.apply(console, args); logFn('log', ...args); },
      error: (...args) => { originalError.apply(console, args); logFn('error', ...args); },
      warn: (...args) => { originalWarn.apply(console, args); logFn('warn', ...args); },
      info: (...args) => { originalLog.apply(console, args); logFn('info', ...args); },
      clear: () => { consoleLogs = []; updateConsoleUI(); }
    };
    // Inject into iframe
    const script = doc.createElement('script');
    script.textContent = `
      (function() {
        const original = { log: console.log, error: console.error, warn: console.warn, info: console.info };
        console.log = function(...args) { original.log.apply(console, args); window.parent.postMessage({type:'live-console', level:'log', msg: args.map(a => typeof a === 'object' ? JSON.stringify(a) : String(a)).join(' ')}, '*'); };
        console.error = function(...args) { original.error.apply(console, args); window.parent.postMessage({type:'live-console', level:'error', msg: args.map(a => typeof a === 'object' ? JSON.stringify(a) : String(a)).join(' ')}, '*'); };
        console.warn = function(...args) { original.warn.apply(console, args); window.parent.postMessage({type:'live-console', level:'warn', msg: args.map(a => typeof a === 'object' ? JSON.stringify(a) : String(a)).join(' ')}, '*'); };
        console.info = function(...args) { original.info.apply(console, args); window.parent.postMessage({type:'live-console', level:'info', msg: args.map(a => typeof a === 'object' ? JSON.stringify(a) : String(a)).join(' ')}, '*'); };
      })();
    `;
    doc.head.appendChild(script);
  };

  const updateConsoleUI = () => {
    const el = $('#live-console');
    if (!el) return;
    el.innerHTML = consoleLogs.map(l => `<div class="live-log live-${l.level}">[${l.level}] ${l.msg}</div>`).join('');
    el.scrollTop = el.scrollHeight;
  };

  const start = async (filePath) => {
    if (kind(filePath) !== 'html') return false;
    currentFile = filePath;
    isLive = true;
    fileHashes = await computeHashes();

    // Show live preview panel
    $('#rn').hidden = false;
    $('#rt').textContent = 'Live: ' + base(filePath);
    rf.hidden = true; ro.hidden = true;

    // Create live preview UI if not exists
    if (!$('#live-preview')) {
      createLivePreviewUI();
    }
    $('#live-preview').hidden = false;
    $('#live-console').innerHTML = '';

    // Build initial HTML
    iframe = document.createElement('iframe');
    iframe.id = 'live-iframe';
    iframe.style.cssText = 'width:100%;height:100%;border:0;background:white;';
    iframe.sandbox = 'allow-scripts allow-same-origin allow-forms';
    $('#live-preview').innerHTML = '';
    $('#live-preview').appendChild(iframe);

    // Load HTML
    const html = buildHTML(currentFile);
    iframe.srcdoc = html;

    // Inject console capture
    iframe.onload = () => {
      injectConsole(iframe.contentDocument);
    };

    // Start watching
    watchTimer = setInterval(checkChanges, 800);
    return true;
  };

  const stop = () => {
    if (watchTimer) clearInterval(watchTimer);
    watchTimer = null;
    isLive = false;
    currentFile = null;
    fileHashes.clear();
    consoleLogs = [];
    if ($('#live-preview')) $('#live-preview').hidden = true;
  };

  const toggle = (filePath) => {
    if (isLive && currentFile === filePath) {
      stop();
      run(); // Fall back to regular run
    } else {
      stop();
      start(filePath);
    }
  };

  const createLivePreviewUI = () => {
    const panel = document.createElement('div');
    panel.id = 'live-preview';
    panel.style.cssText = 'display:flex;flex-direction:column;height:100%;background:white;';
    panel.innerHTML = `
      <div style="display:flex;align-items:center;gap:8px;padding:8px;border-bottom:1px solid var(--ln);background:var(--pn);">
        <span style="font-size:12px;color:var(--dm);">Live Preview</span>
        <span id="live-status" style="font-size:10px;padding:2px 6px;border-radius:3px;background:var(--ac);color:white;">LIVE</span>
        <button id="live-stop" style="margin-left:auto;padding:4px 8px;border-radius:3px;border:1px solid var(--ln);background:var(--bg);font-size:11px;">Stop</button>
        <button id="live-console-toggle" style="padding:4px 8px;border-radius:3px;border:1px solid var(--ln);background:var(--bg);font-size:11px;">Console</button>
      </div>
      <div id="live-preview-area" style="flex:1;position:relative;"></div>
      <div id="live-console" style="height:120px;overflow:auto;background:#1e1f22;color:#dfe1e5;font:11px/1.4 var(--mono);padding:8px;display:none;border-top:1px solid var(--ln);"></div>
    `;
    const rn = $('#rn');
    rn.style.display = 'flex';
    rn.style.flexDirection = 'column';
    rn.insertBefore(panel, rn.firstChild);

    $('#live-stop').onclick = () => { stop(); run(); };
    $('#live-console-toggle').onclick = () => {
      const c = $('#live-console');
      c.style.display = c.style.display === 'none' ? 'block' : 'none';
    };

    // Listen for console messages from iframe
    window.addEventListener('message', (e) => {
      if (e.data && e.data.type === 'live-console') {
        consoleLogs.push({ level: e.data.level, msg: e.data.msg, time: Date.now() });
        updateConsoleUI();
      }
    });
  };

  return { start, stop, toggle, isLive: () => isLive };
})();
// ---- run ----
const textAt=p=>p===S.active?docText(p):(cache[p]?cache[p].doc.toString():(S.files[p]!==undefined?S.files[p]:null));
const refFile=(ref,basePath)=>{
  if(S.files[ref]!==undefined)return textAt(ref);
  const p=npath(dirOf(basePath),ref.replace(/^\.\//,''));
  if(S.files[p]!==undefined)return textAt(p);
  const name=ref.split('/').pop();
  const hit=Object.keys(S.files).find(k=>k===name||k.endsWith('/'+name));
  return hit?textAt(hit):null;
};
function run(){
  const n=S.active;if(!n)return;
  const k=kind(n),ro=$('#ro'),rf=$('#rf');
  if(k==='form'&&!rawForms.has(n)&&designer){
    $('#rt').textContent=base(n);
    if(designer.activePath()!==n)designer.show(n,S.files[n]||'',{mode:'preview'});
    if(!designer.model()){
      $('#rn').hidden=false;rf.hidden=true;ro.hidden=false;
      ro.textContent='This form has invalid JSON. Fix it with Edit as text.';
      return;
    }
    $('#rn').hidden=true;
    designer.preview();
    return;
  }
  if(k==='java'){
    const fp=npath(dirOf(n),base(n).replace(/\.java$/i,'')+'.form.json');
    if(V.nodes[fp]&&!rawForms.has(fp)){
      $('#rn').hidden=true;
      openF(fp).then(()=>{if(designer&&designer.activePath()===fp)designer.preview()});
      return;
    }
  }
  const code=docText(n);S.files[n]=code;
  $('#rn').hidden=false;$('#rt').textContent=base(n);rf.hidden=true;ro.hidden=false;
  if(k==='js'){
    const out=[],f=(...a)=>out.push(a.map(x=>typeof x==='object'?JSON.stringify(x):String(x)).join(' '));
    try{new Function('console',code)({log:f,info:f,warn:f,error:f})}catch(e){out.push('Uncaught '+e.message)}
    ro.textContent=(out.join('\n')||'(no output)')+'\n\nProcess finished';
  }else if(k==='html'){
    // Try live preview first; fall back to regular run if user stops it
    if(!LivePreview.isLive() || LivePreview.toggle(n)) return;
    // If live preview was stopped, fall through to regular run
    // Check if user wants to open in external browser
    const useBrowser = localStorage.getItem('pc_open_html_in_browser') === 'true';
    if (useBrowser) {
      openInBrowser(n);
      return;
    }
    const h=code
      .replace(/<link[^>]*href="([^"]+)"[^>]*>/g,(m,p)=>{const s=refFile(p,n);return s!==null?'<style>'+s+'</style>':m})
      .replace(/<script[^>]*src="([^"]+)"[^>]*><\/script>/g,(m,p)=>{const s=refFile(p,n);return s!==null?'<script>'+s+'<\/script>':m});
    ro.hidden=true;rf.hidden=false;rf.srcdoc=h;
  }else if(k==='form')ro.textContent='This form has invalid JSON. Fix it with Edit as text.';
  else if(k==='java')ro.textContent='This Java file has no Swing form yet. Tap Design UI in the toolbar to build one, or compile and run it with javac or Maven on a PC.';
  else ro.textContent='Run works with .js, .html and Swing forms.';
}
function openInBrowser(filePath) {
  const code = S.files[filePath] || docText(filePath);
  const html = code
    .replace(/<link[^>]*href="([^"]+)"[^>]*>/g, (m, p) => { const s = refFile(p, filePath); return s !== null ? '<style>' + s + '</style>' : m; })
    .replace(/<script[^>]*src="([^"]+)"[^>]*><\/script>/g, (m, p) => { const s = refFile(p, filePath); return s !== null ? '<script>' + s + '<\/script>' : m; });
  try {
    const blob = new Blob([html], { type: 'text/html' });
    const url = URL.createObjectURL(blob);
    window.open(url, '_blank');
    toast('Opening in browser...');
  } catch (e) {
    toast('Could not open in browser');
  }
}
$('#runb').onclick=run;$('#rx').onclick=()=>{$('#rn').hidden=true};

// ---- hardware keyboard + Escape ----
document.addEventListener('keydown',e=>{
  if(e.defaultPrevented||e.isComposing)return;
  if(e.key==='Escape'){
    if(!$('#md').hidden){$('#mc').click();e.preventDefault();return}
    if(!$('#ss').hidden){closeSheet();e.preventDefault();return}
    if(!$('#cp').hidden){closePalette();e.preventDefault();return}
    if(!$('#kb').hidden){closeKeyBar();e.preventDefault();return}
    if(!$('#es').hidden){$('#es').hidden=true;e.preventDefault();return}
    if(!$('#sc').hidden){sc.hidden=true;e.preventDefault();return}
    if(!$('#qk').hidden){$('#qk').hidden=true;qkToken++;e.preventDefault();return}
    if(!$('#ff').hidden){$('#ff').hidden=true;ffToken++;e.preventDefault();return}
    if(!$('#np').hidden){closeNewProject();e.preventDefault();return}
    if(!$('#fd').hidden){closeFind();e.preventDefault();return}
    if(document.body.classList.contains('o')){drawer(0);e.preventDefault()}
    return;
  }
  if(designer&&designer.isActive()&&['#md','#ss','#cp','#kb','#es','#sc','#qk','#ff','#np','#fd'].every(s=>$(s).hidden)){
    if(designer.key(e)){e.preventDefault();return}
  }
  if(!(e.ctrlKey||e.metaKey)||e.altKey)return;
  const k=e.key.toLowerCase();
  let fn=null;
  if(k==='s'&&!e.shiftKey)fn=saveNow;
  else if(k==='p'&&e.shiftKey)fn=openPalette;
  else if(k==='p')fn=quickOpen;
  else if(k==='f'&&e.shiftKey)fn=()=>openFindFiles(false);
  else if(k==='h'&&e.shiftKey)fn=()=>openFindFiles(true);
  else if(k==='f')fn=()=>{if(!(designer&&designer.isActive()))findOpen()};
  else if(k==='g')fn=goLine;
  else if(k==='b')fn=toggleSidebar;
  else if(k==='w'&&!e.shiftKey)fn=()=>{if(S.active!=null)closeF(S.active)};
  if(fn){e.preventDefault();fn()}
});

const vv=window.visualViewport;
if(vv){const f=()=>{document.documentElement.style.height=vv.height+'px';scrollTo(0,0)};vv.addEventListener('resize',f);vv.addEventListener('scroll',()=>scrollTo(0,0));f()}

// ---- Swing designer wiring ----
function syncDesignerStatus(){
  const act=!!(designer&&designer.isActive());
  const d=$('#dsg'),r=$('#rdsg');
  if(d)d.classList.toggle('on',act);
  if(r){r.hidden=d?d.hidden:true}
  const k=$('#keys');
  if(k&&act)k.hidden=true;
  const fb=$('#findb');
  if(fb)fb.hidden=S.active==null||act;
  status();
  saveState();
}

async function saveSwingModel(model,formPath){
  const path=formPath||(designer&&designer.activePath());
  if(!path||!isFormFile(path)||!V.nodes[path])return false;
  const jsonText=serializeForm(model);
  const code=generateJava(model);
  const jp=javaPathFor(path,model);
  let created=false;
  try{
    S.files[path]=jsonText;
    await F.write(path,jsonText);
    let node=V.nodes[jp];
    if(!node){
      const parent=V.nodes[path].parent||'';
      const pname=V.nodes[parent];if(!pname)throw new Error('No parent folder');
      const fname=base(jp);
      const existing=V.nodes[npath(parent,fname)];
      if(existing&&!existing.dir)node=existing;
      else{
        const r=await Folder.create({parentId:pname.id,name:fname,dir:false});
        node=addNode(parent,r);
        created=true;
      }
      if(node.path!==jp&&node.name!==fname)throw new Error('Could not create Java file');
    }
    S.files[jp]=code;
    delete cache[jp];
    await F.write(jp,code);
    V.dirty.delete(jp);
    if(S.files[path]===jsonText)V.dirty.delete(path);
    if(created){invalidateIndex();try{await refresh(V.nodes[path].parent||'')}catch(e){};tree()}
    else if(S.active===path)tabState();
    if(S.active===path)saveState();
    return true;
  }catch(e){
    toast('Save failed: '+base(path));
    return false;
  }
}

function designerAction(){
  const n=S.active;if(!n)return;
  if(isFormFile(n)){
    if(rawForms.has(n)){
      const text=docText(n);
      rawForms.delete(n);S.files[n]=text;delete cache[n];cur=null;load();
    }else if(designer){
      designer.setMode('design');
      drawer(0);
    }
    return;
  }
  if(kind(n)!=='java'||!designer)return;
  const fp=npath(dirOf(n),base(n).replace(/\.java$/i,'')+'.form.json');
  if(V.nodes[fp]){
    if(rawForms.has(fp))rawForms.delete(fp);
    openF(fp).then(()=>{
      if(designer&&designer.activePath()===fp)designer.setMode('design');
    });
    drawer(0);
    return;
  }
  sheet('Create a Swing form for '+base(n)+'? The generated Java will replace its current code.',[
    {label:'Create form',run:()=>createSwingFormForJava(n)},
    {label:'Cancel'}
  ]);
}

async function createSwingFormForJava(javaPath){
  const parent=dirOf(javaPath);
  const rootDir=V.nodes[parent];if(!rootDir||!rootDir.dir){toast('Open a folder first');return}
  const fname=base(javaPath).replace(/\.java$/i,'')+'.form.json';
  const fp=npath(parent,fname);
  if(V.nodes[fp]){await openF(fp);drawer(0);return}
  const cls=classNameFromFormPath(javaPath);
  let old='';
  try{old=javaPath===S.active?docText(javaPath):(S.files[javaPath]!==undefined?S.files[javaPath]:(await F.read(javaPath)))}catch(e){}
  const pm=/^\s*package\s+([A-Za-z_$][\w$]*(?:\.[A-Za-z_$][\w$]*)*)\s*;/m.exec(old||'');
  const model=newForm(cls,cls);
  if(pm)model.packageName=pm[1];
  const json=serializeForm(model),code=generateJava(model);
  try{
    const r=await Folder.create({parentId:rootDir.id,name:fname,dir:false});
    addNode(parent,r);
    S.files[fp]=json;V.dirty.delete(fp);
    await F.write(fp,json);
    S.files[javaPath]=code;delete cache[javaPath];V.dirty.delete(javaPath);
    await F.write(javaPath,code);
    invalidateIndex();
    try{await refresh(parent)}catch(e){}
    tree();
    cur=null;
    await openF(fp);
    drawer(0);
  }catch(e){toast('Could not create form')}
}

designer=createDesigner({
  root:$('#designer'),
  isWide,
  editRaw:path=>{rawForms.add(path);delete cache[path];cur=null;load()},
  modelChanged:(path,text)=>{
    S.files[path]=text;
    V.dirty.add(path);
    tabState();saveState();
  },
  saveModel:saveSwingModel,
  openJava:(path)=>{openF(path);drawer(0)},
  onState:()=>syncDesignerStatus()
});

// ---- New UI Logic: Header, Tabs, Bottom Bar, Run Dropdown, Sheets ----

// Header project switcher
let hdrProjSwitchOpen = false;
function toggleHdrProjSwitch(){
  hdrProjSwitchOpen = !hdrProjSwitchOpen;
  $('#hdrProjSwitch').setAttribute('aria-expanded', hdrProjSwitchOpen);
  if(hdrProjSwitchOpen) showHdrProjMenu();
  else hideHdrProjMenu();
}
function showHdrProjMenu(){
  const menu = $('#hdrProjMenu') || createHdrProjMenu();
  const rect = $('#hdrProjSwitch').getBoundingClientRect();
  menu.style.top = (rect.bottom + 4) + 'px';
  menu.style.left = (rect.left - 160) + 'px';
  menu.hidden = false;
  document.addEventListener('click', hideHdrProjMenuOnOutside, true);
}
function hideHdrProjMenu(){
  const menu = $('#hdrProjMenu');
  if(menu) menu.hidden = true;
  document.removeEventListener('click', hideHdrProjMenuOnOutside, true);
}
function hideHdrProjMenuOnOutside(e){
  const menu = $('#hdrProjMenu');
  const btn = $('#hdrProjSwitch');
  if(menu && !menu.contains(e.target) && e.target !== btn) hideHdrProjMenu();
}
function createHdrProjMenu(){
  const menu = document.createElement('div');
  menu.id = 'hdrProjMenu';
  menu.className = 'sh';
  menu.style.cssText = 'position:fixed;top:0;left:0;right:0;bottom:0;z-index:9;display:flex;align-items:flex-start;justify-content:flex-end;padding:50px 16px 16px;pointer-events:none;background:transparent';
  menu.hidden = true;
  menu.innerHTML = `
    <div style="width:280px;max-width:90vw;background:var(--pn);border:1px solid var(--ln);border-radius:var(--radius-lg);box-shadow:var(--shadow);overflow:hidden;pointer-events:auto">
      <div style="padding:12px 16px;border-bottom:1px solid var(--ln);display:flex;align-items:center;justify-content:space-between">
        <b style="font-size:13px">Switch Project</b>
        <button id="hdrProjNew" class="go" style="padding:6px 12px;border-radius:var(--radius-sm);font-size:12px">New Project</button>
      </div>
      <div id="hdrProjList" style="max-height:300px;overflow:auto"></div>
      <div style="padding:12px;border-top:1px solid var(--ln);border-bottom:1px solid var(--ln)">
        <label style="display:flex;align-items:center;gap:8px;font-size:12px;color:var(--dm)">
          <input type="checkbox" id="hdrShowRecent" checked>
          <span>Show recent folders</span>
        </label>
      </div>
    </div>
  `;
  document.body.appendChild(menu);
  $('#hdrProjNew').onclick = () => { hideHdrProjMenu(); openNewProject(); };
  $('#hdrShowRecent').onchange = () => renderHdrProjList();
  renderHdrProjList();
  return menu;
}
function renderHdrProjList(){
  const list = $('#hdrProjList');
  if(!list) return;
  list.innerHTML = '';
  const recent = recentProjects.slice(0, 10);
  if(!recent.length){
    list.innerHTML = '<div style="padding:16px;color:var(--dm);font-size:12px;text-align:center">No recent folders</div>';
    return;
  }
  for(const r of recent){
    const item = document.createElement('button');
    item.className = 'da';
    item.style.cssText = 'width:100%;text-align:left;padding:12px 16px;border-bottom:1px solid var(--ln);background:transparent;color:var(--fg);font-size:13px';
    item.innerHTML = `<svg class="mi" aria-hidden="true"><use href="#i-folder"/></svg>${r.name}`;
    item.onclick = () => { hideHdrProjMenu(); pickFolderById(r.id, r.name); };
    list.appendChild(item);
  }
}

// Header problems button
function onHdrProblemsClick(){
  if(!S.active) return;
  const problems = getProblems(S.active);
  if(!problems.length){ toast('No problems'); return; }
  openSheet('Problems', function(){ renderProblemsSheet(problems); });
}
$('#hdrProblems').onclick = onHdrProblemsClick;

// Tabs: render with file-type badge and close button
function renderTabs(){
  const tb=$('#tabs'); tb.innerHTML='';
  S.open.forEach(n=>{
    const k=kind(n), d=document.createElement('div');
    d.className='tab'+(n===S.active?' on':'');
    d.setAttribute('role','tab'); d.setAttribute('aria-selected',n===S.active?'true':'false'); d.setAttribute('aria-label',n);
    d.tabIndex=0;
    const badge = IC[k] ? `<i class="fi" aria-hidden="true" data-t="${IC[k][1]}" style="background:${IC[k][0]};color:${IC[k][2]}"></i>` : '';
    d.innerHTML = badge + '<span></span>' + (V.dirty.has(n)?'<em class="dt" aria-hidden="true"></em>':'') + '<button></button>';
    d.children[1].textContent = base(n); d.title = n;
    d.onclick = () => openF(n);
    d.lastChild.onclick = e => { e.stopPropagation(); closeF(n); };
    d.onkeydown = e => {
      if(e.target!==d) return;
      if(e.key==='Enter'||e.key===' '){e.preventDefault();openF(n)}
      else if(e.key==='ArrowRight'||e.key==='ArrowLeft'){
        e.preventDefault();
        const i=S.open.indexOf(n), j=(i+(e.key==='ArrowRight'?1:-1)+S.open.length)%S.open.length;
        const next=tb.children[j]; if(next) next.focus();
      }
    };
    tb.appendChild(d);
  });
  const a=tb.querySelector('.on'); if(a) a.scrollIntoView({inline:'nearest',block:'nearest'});
  renderNav(); saveState();
}

// Bottom bar sheet switching
let activeSheet = 'files';
function switchSheet(name){
  activeSheet = name;
  $('#bottomBar').querySelectorAll('.bottom-bar-item').forEach(b=>{
    b.classList.toggle('on', b.dataset.sheet === name);
  });
  openSheet(name);
}

function openSheet(name){
  // Close any open sheets first
  closeAllSheets();
  
  const sheetMap = {
    files: () => { drawer(1); },
    recent: () => { renderRecent(); openRecentSheet(); },
    search: () => { openFindFiles(false); },
    structure: () => { openStructureSheet(); },
    output: () => { if(S.active) run(); },
    problems: () => { if(S.active) openProblemsSheet(); }
  };
  
  if(sheetMap[name]) sheetMap[name]();
}

function closeAllSheets(){
  drawer(0);
  $('#ff').hidden = true;
  $('#qk').hidden = true;
  $('#sc').hidden = true;
  $('#es').hidden = true;
  $('#sc').hidden = true;
  $('#np').hidden = true;
  $('#kb').hidden = true;
  if(typeof closeSheet === 'function') closeSheet();
  if(typeof closePalette === 'function') closePalette();
  if(typeof closeFind === 'function') closeFind();
  if(typeof closeKeyBar === 'function') closeKeyBar();
  if(typeof closeNewProject === 'function') closeNewProject();
}

function openRecentSheet(){
  renderRecent();
  const recent = $('#recent');
  if(recent) recent.hidden = false;
}

function openStructureSheet(){
  if(!S.active){ toast('Open a file first'); return; }
  const outline = getOutline(S.active);
  if(!outline.length){ toast('No structure found'); return; }
  openSheetContent('Structure', function(content){ renderStructureSheet(outline, content); });
}

function openProblemsSheet(){
  if(!S.active){ toast('Open a file first'); return; }
  const problems = getProblems(S.active);
  if(!problems.length){ toast('No problems'); return; }
  openSheetContent('Problems', function(content){ renderProblemsSheet(problems, content); });
}

function openSheetContent(title, contentFn){
  const sheet = $('#sh');
  const content = $('#si');
  $('#st').textContent = title;
  content.innerHTML = '';
  contentFn(content);
  sheet.hidden = false; $('#sh').hidden = false;
}

function renderStructureSheet(outline, content){
  content.innerHTML = '';
  if(!outline.length){
    content.textContent = 'No structure found';
    return;
  }
  for(const item of outline){
    const row = document.createElement('div');
    row.className = 'da';
    row.style.cssText = 'padding:12px 16px;border-bottom:1px solid var(--ln);font-size:13px;cursor:pointer';
    row.textContent = item.name + ' ' + (item.line ? `(${item.line})` : '');
    row.onclick = () => { closeSheet(); jumpToLine(item.line); };
    content.appendChild(row);
  }
}

function renderProblemsSheet(problems, content){
  content.innerHTML = '';
  if(!problems.length){
    content.textContent = 'No problems';
    return;
  }
  for(const p of problems){
    const row = document.createElement('div');
    row.className = 'da';
    row.style.cssText = 'padding:12px 16px;border-bottom:1px solid var(--ln);font-size:12.5px;cursor:pointer';
    row.innerHTML = `<b style="color:var(--danger)">${p.severity}</b> <span>${p.message}</span> <span style="color:var(--dm);font-size:11px">Line ${p.line}</span>`;
    row.onclick = () => { closeSheet(); jumpToLine(p.line); };
    content.appendChild(row);
  }
}

function getProblems(filePath){
  const linter = getLinter(kind(filePath));
  if(!linter) return [];
  const text = S.files[filePath] || '';
  const diagnostics = [];
  
  // Run the linter on the text
  try {
    // Create a minimal EditorView to run the linter
    const tempState = EditorState.create({doc: text});
    const tempView = new EditorView({state: tempState, parent: document.createElement('div')});
    const results = linter(tempView);
    tempView.destroy();
    
    for(const d of results){
      const line = tempState.doc.lineAt(d.from).number;
      diagnostics.push({
        line,
        severity: d.severity || 'error',
        message: d.message
      });
    }
  } catch(e) {
    // Fallback: basic syntax check
    try { new Function(text); } 
    catch(e) {
      const match = e.message.match(/line (\d+)/i);
      const line = match ? parseInt(match[1], 10) : 1;
      diagnostics.push({ line, severity: 'error', message: e.message });
    }
  }
  return diagnostics;
}

function getOutline(filePath){
  const text = S.files[filePath] || '';
  if(!text) return [];
  const kindType = kind(filePath);
  const lang = LANG[kindType];
  if(!lang) return [];
  
  try {
    const state = EditorState.create({doc: text, extensions: [lang]});
    const tree = syntaxTree(state);
    const outline = [];
    
    tree.iterate({
      enter: (type, from, to) => {
        const name = type.name;
        // Look for function/class/method definitions
        if(name && (
          name.endsWith('Function') || 
          name.endsWith('FunctionDeclaration') ||
          name.endsWith('FunctionExpression') ||
          name.endsWith('ArrowFunction') ||
          name.endsWith('MethodDefinition') ||
          name.endsWith('ClassDeclaration') ||
          name.endsWith('ClassExpression') ||
          name === 'function_declaration' ||
          name === 'method_definition' ||
          name === 'class_declaration' ||
          name === 'function_definition' ||
          name === 'class_definition'
        )){
          const line = state.doc.lineAt(from).number;
          let nameStr = '';
          // Try to find the name
          tree.iterate({
            enter: (t, f, t2) => {
              if(t.name === 'identifier' || t.name === 'property_identifier' || t.name === 'function_name' || t.name === 'class_name'){
                nameStr = text.substring(f, t2);
              }
            },
            from, to
          });
          if(nameStr){
            outline.push({ name: nameStr, line, type: name.includes('Class') ? 'class' : 'function' });
          }
        }
      },
      from: 0,
      to: text.length
    });
    return outline;
  } catch(e) {
    return [];
  }
}

function jumpToLine(line){
  if(!S.active) return;
  const l = view.state.doc.line(Math.min(line, view.state.doc.lines));
  view.dispatch({selection:{anchor:l.from}, scrollIntoView:true});
  view.focus();
}

// Run button dropdown
let runDropdownOpen = false;
$('#runBtnMain').onclick = () => {
  runDropdownOpen = !runDropdownOpen;
  $('#runBtnMain').setAttribute('aria-expanded', runDropdownOpen);
  $('#runDropdown').classList.toggle('show', runDropdownOpen);
};

document.querySelectorAll('#runDropdown button').forEach(btn=>{
  btn.onclick = () => {
    runDropdownOpen = false;
    $('#runDropdown').classList.remove('show');
    $('#runBtnMain').setAttribute('aria-expanded', 'false');
    const action = btn.dataset.action;
    if(action === 'run-app') run();
    else if(action === 'run-file') run();
    else if(action === 'run-browser') openInBrowser(S.active);
  };
});

document.addEventListener('click', e=>{
  if(runDropdownOpen && !$('#runBtnFloat').contains(e.target)){
    runDropdownOpen = false;
    $('#runDropdown').classList.remove('show');
    $('#runBtnMain').setAttribute('aria-expanded', 'false');
  }
});

// Initialize event listeners after DOM is ready
function initEventListeners(){
  // Header menu (drawer toggle)
  $('#hdr-menu').onclick = () => toggleSidebar();

  // Header project switcher
  $('#hdrProjSwitch').onclick = () => toggleHdrProjSwitch();

  // Header search
  $('#hdrFind').onclick = () => openFindFiles(false);

  // Header problems button
  $('#hdrProblems').onclick = () => {
    if(!S.active) return;
    const problems = getProblems(S.active);
    if(!problems.length){ toast('No problems'); return; }
    openSheet('Problems', function(){ renderProblemsSheet(problems); });
  };

  // Header more (command palette)
  $('#hdrMore').onclick = () => openPalette();

  // Header run button
  $('#hdrRun').onclick = () => {
    if(S.active && kind(S.active) === 'html'){
      runDropdownOpen = !runDropdownOpen;
      $('#runBtnMain').setAttribute('aria-expanded', runDropdownOpen);
      $('#runDropdown').classList.toggle('show', runDropdownOpen);
    } else {
      run();
    }
  };

  // Run dropdown buttons
  document.querySelectorAll('#runDropdown button').forEach(btn=>{
    btn.onclick = () => {
      runDropdownOpen = false;
      $('#runDropdown').classList.remove('show');
      $('#runBtnMain').setAttribute('aria-expanded', 'false');
      const action = btn.dataset.action;
      if(action === 'run-app') run();
      else if(action === 'run-file') run();
      else if(action === 'run-browser') openInBrowser(S.active);
    };
  });

  // Run button dropdown toggle
  $('#runBtnMain').onclick = () => {
    runDropdownOpen = !runDropdownOpen;
    $('#runBtnMain').setAttribute('aria-expanded', runDropdownOpen);
    $('#runDropdown').classList.toggle('show', runDropdownOpen);
  };

  // Close dropdown on outside click
  document.addEventListener('click', (e)=>{
    if(runDropdownOpen && !$('#runBtnFloat').contains(e.target)){
      runDropdownOpen = false;
      $('#runDropdown').classList.remove('show');
      $('#runBtnMain').setAttribute('aria-expanded', 'false');
    }
  });

  // Bottom bar items
  document.querySelectorAll('#bottomBar .bottom-bar-item').forEach(btn=>{
    btn.onclick = () => switchSheet(btn.dataset.sheet);
  });
}

// Initialize bottom bar visibility on mobile
function updateBottomBarVisibility(){
  const isMobile = window.matchMedia('(max-width: 719px)').matches;
  const bottomBar = $('#bottomBar');
  const runBtnFloat = $('#runBtnFloat');
  if(bottomBar) bottomBar.hidden = !isMobile;
  if(runBtnFloat) runBtnFloat.hidden = !isMobile || !S.active || kind(S.active) !== 'html';
  if($('#runb')) $('#runb').hidden = isMobile;
  if($('#keys')) $('#keys').hidden = isMobile;
  if(isMobile && $('#runBtnMain')){
    $('#runBtnMain').textContent = S.active ? 'Run ' + base(S.active) : 'Run';
  }
  // Force reflow to ensure visibility updates
  if(bottomBar && !bottomBar.hidden) bottomBar.style.display = 'flex';
}

window.addEventListener('resize', updateBottomBarVisibility);

// Keyboard handling: hide bottom bar and run button when keyboard opens
let keyboardOpen = false;
const originalViewportHeight = window.innerHeight;
window.addEventListener('resize', ()=>{
  const heightDiff = originalViewportHeight - window.innerHeight;
  const isKeyboardOpen = heightDiff > 150;
  if(isKeyboardOpen !== keyboardOpen){
    keyboardOpen = isKeyboardOpen;
    $('#bottomBar').style.display = keyboardOpen ? 'none' : 'flex';
    $('#runBtnFloat').style.display = keyboardOpen ? 'none' : 'block';
  }
});
 
// Sync recent projects with header
const originalAddRecent = addRecent;
addRecent = function(name, id){
  originalAddRecent(name, id);
  renderHdrProjList();
};

const originalLoad = load;
load = function(){
  originalLoad();
  updateBottomBarVisibility();
  renderHdrProjList();
};

const originalOpenF = openF;
openF = function(path){
  originalOpenF(path);
  updateBottomBarVisibility();
};

const originalCloseF = closeF;
closeF = function(path){
  originalCloseF(path);
  updateBottomBarVisibility();
};

// ---- start ----
(async()=>{
  // Upgrades from builds that had an app-private sandbox: clear those demo files.
  try{
    if(!localStorage.getItem('pc5')){
      localStorage.setItem('pc5','1');
      await Filesystem.rmdir({path:'ws',directory:Directory.Data,recursive:true});
    }
  }catch(e){}

  let folder=null;
  if(Capacitor.isNativePlatform()){try{folder=await Folder.current()}catch(e){}}
  if(folder&&folder.id){
    try{await mount(folder)}
    catch(e){resetWorkspace();toast('Folder access lost — open the folder again')}
  }else resetWorkspace();

  const p=readPref();
  if(V.mode==='folder'){
    for(const e of p.expanded||[]){
      try{const n=await ensurePath(e);if(n&&n.dir){n.expanded=true;await loadKids(n.path)}}catch(err){}
    }
    S.open=[];S.active=null;
    for(const path of p.open||[]){
      try{if(await ensurePath(path))S.open.push(path)}catch(err){}
    }
    for(const path of S.open){
      if(!(path in S.files)){try{S.files[path]=await F.read(path)}catch(err){}}
    }
    S.active=p.active&&S.open.includes(p.active)?p.active:S.open[0]||null;
  }
  load();
  renderRecent();
  updateBottomBarVisibility();
  initEventListeners();
})();
