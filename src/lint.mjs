// Linting (error detection while typing) for ALL supported languages
// Uses CodeMirror 6 linter() extension
import {linter} from '@codemirror/lint';

// JavaScript/TypeScript linter - syntax errors, unused vars, missing semicolons
export const jsLint = linter(view => {
  const text = view.state.doc.toString();
  const diagnostics = [];
  try { new Function(text); }
  catch (e) {
    const msg = e.message;
    const match = msg.match(/line (\d+)/i);
    const line = match ? parseInt(match[1], 10) - 1 : 0;
    const doc = view.state.doc;
    const from = doc.line(Math.min(line + 1, doc.lines)).from;
    const to = doc.line(Math.min(line + 1, doc.lines)).to;
    diagnostics.push({ from, to, severity: 'error', message: msg });
  }
  const lines = text.split('\n');
  lines.forEach((line, i) => {
    const unusedVar = line.match(/\b(var|let|const)\s+(\w+)\s*[=;]/);
    if (unusedVar && !text.includes(unusedVar[2] + '(') && !new RegExp(`\\.${unusedVar[2]}\\b`).test(text)) {
      const from = view.state.doc.line(i + 1).from + line.indexOf(unusedVar[2]);
      const to = from + unusedVar[2].length;
      diagnostics.push({ from, to, severity: 'warning', message: `Unused variable: ${unusedVar[2]}` });
    }
    if (line.trim() && !/^[}\]{};,]/.test(line.trim()) && !/[;{}]$/.test(line.trim()) && !/^\s*\/\//.test(line) && !/^\s*\*/.test(line) && !/^\s*@/.test(line)) {
      const from = view.state.doc.line(i + 1).to - 1;
      const to = view.state.doc.line(i + 1).to;
      diagnostics.push({ from, to, severity: 'info', message: 'Missing semicolon' });
    }
  });
  return diagnostics;
});

// Python linter - basic syntax
export const pythonLint = linter(view => {
  const text = view.state.doc.toString();
  const diagnostics = [];
  const lines = text.split('\n');
  let expectedIndent = 0;
  lines.forEach((line, i) => {
    const indent = line.match(/^(\s*)/)[1].length;
    const trimmed = line.trim();
    if (trimmed.endsWith(':')) expectedIndent = indent + 4;
    else if (trimmed && indent !== expectedIndent && indent % 4 !== 0) {
      diagnostics.push({ from: view.state.doc.line(i + 1).from, to: view.state.doc.line(i + 1).from + indent, severity: 'warning', message: 'Inconsistent indentation (use 4 spaces)' });
    }
    if (trimmed.match(/^(if|elif|else|for|while|def|class|try|except|finally|with|import|from)\b/) && !trimmed.endsWith(':')) {
      diagnostics.push({ from: view.state.doc.line(i + 1).from, to: view.state.doc.line(i + 1).to, severity: 'error', message: 'Missing colon (:)' });
    }
  });
  return diagnostics;
});

// Java linter
export const javaLint = linter(view => {
  const text = view.state.doc.toString();
  const diagnostics = [];
  const lines = text.split('\n');
  lines.forEach((line, i) => {
    const trimmed = line.trim();
    if (trimmed && !/^[}\]{};,]/.test(trimmed) && !/[;{}]$/.test(trimmed) && !/^\s*\/\//.test(trimmed) && !/^\s*\*/.test(trimmed) && !/^\s*@/.test(trimmed) && !/^\s*(if|else|for|while|do|switch|try|catch|finally|synchronized)\b/.test(trimmed)) {
      const from = view.state.doc.line(i + 1).to - 1;
      const to = view.state.doc.line(i + 1).to;
      diagnostics.push({ from, to, severity: 'info', message: 'Missing semicolon' });
    }
  });
  let braceCount = 0;
  for (let i = 0; i < text.length; i++) { if (text[i] === '{') braceCount++; else if (text[i] === '}') braceCount--; }
  if (braceCount !== 0) diagnostics.push({ from: 0, to: text.length, severity: 'error', message: `Unbalanced braces: ${braceCount > 0 ? 'missing' : 'extra'} ${Math.abs(braceCount)} }` });
  return diagnostics;
});

// C/C++ linter
export const cppLint = linter(view => {
  const text = view.state.doc.toString();
  const diagnostics = [];
  let braceCount = 0;
  for (let i = 0; i < text.length; i++) { if (text[i] === '{') braceCount++; else if (text[i] === '}') braceCount--; }
  if (braceCount !== 0) diagnostics.push({ from: 0, to: text.length, severity: 'error', message: `Unbalanced braces: ${Math.abs(braceCount)} ${braceCount > 0 ? 'missing' : 'extra'} }` });
  const lines = text.split('\n');
  lines.forEach((line, i) => {
    const trimmed = line.trim();
    if (trimmed && !/^[}\]{};,]/.test(trimmed) && !/[;{}]$/.test(trimmed) && !/^\s*\/\//.test(trimmed) && !/^\s*\*/.test(trimmed) && !/^\s*#/.test(trimmed)) {
      const from = view.state.doc.line(i + 1).to - 1;
      const to = view.state.doc.line(i + 1).to;
      diagnostics.push({ from, to, severity: 'info', message: 'Missing semicolon' });
    }
  });
  return diagnostics;
});

// C# linter
export const csharpLint = linter(view => {
  const text = view.state.doc.toString();
  const diagnostics = [];
  let braceCount = 0;
  for (let i = 0; i < text.length; i++) { if (text[i] === '{') braceCount++; else if (text[i] === '}') braceCount--; }
  if (braceCount !== 0) diagnostics.push({ from: 0, to: text.length, severity: 'error', message: `Unbalanced braces: ${Math.abs(braceCount)} ${braceCount > 0 ? 'missing' : 'extra'} }` });
  const lines = text.split('\n');
  lines.forEach((line, i) => {
    const trimmed = line.trim();
    if (trimmed && !/^[}\]{};,]/.test(trimmed) && !/[;{}]$/.test(trimmed) && !/^\s*\/\//.test(trimmed) && !/^\s*\*/.test(trimmed)) {
      const from = view.state.doc.line(i + 1).to - 1;
      const to = view.state.doc.line(i + 1).to;
      diagnostics.push({ from, to, severity: 'info', message: 'Missing semicolon' });
    }
  });
  return diagnostics;
});

// Rust linter
export const rustLint = linter(view => {
  const text = view.state.doc.toString();
  const diagnostics = [];
  let braceCount = 0;
  for (let i = 0; i < text.length; i++) { if (text[i] === '{') braceCount++; else if (text[i] === '}') braceCount--; }
  if (braceCount !== 0) diagnostics.push({ from: 0, to: text.length, severity: 'error', message: `Unbalanced braces: ${Math.abs(braceCount)} ${braceCount > 0 ? 'missing' : 'extra'} }` });
  const lines = text.split('\n');
  lines.forEach((line, i) => {
    const trimmed = line.trim();
    if (trimmed && !/^[}\]{};,]/.test(trimmed) && !/[;{}]$/.test(trimmed) && !/^\s*\/\//.test(trimmed) && !/^\s*fn\b/.test(trimmed) && !/^\s*let\b/.test(trimmed) && !/^\s*const\b/.test(trimmed)) {
      const from = view.state.doc.line(i + 1).to - 1;
      const to = view.state.doc.line(i + 1).to;
      diagnostics.push({ from, to, severity: 'info', message: 'Missing semicolon' });
    }
  });
  return diagnostics;
});

// Go linter
export const goLint = linter(view => {
  const text = view.state.doc.toString();
  const diagnostics = [];
  let braceCount = 0;
  for (let i = 0; i < text.length; i++) { if (text[i] === '{') braceCount++; else if (text[i] === '}') braceCount--; }
  if (braceCount !== 0) diagnostics.push({ from: 0, to: text.length, severity: 'error', message: `Unbalanced braces: ${Math.abs(braceCount)} ${braceCount > 0 ? 'missing' : 'extra'} }` });
  return diagnostics;
});

// PHP linter
export const phpLint = linter(view => {
  const text = view.state.doc.toString();
  const diagnostics = [];
  let braceCount = 0;
  for (let i = 0; i < text.length; i++) { if (text[i] === '{') braceCount++; else if (text[i] === '}') braceCount--; }
  if (braceCount !== 0) diagnostics.push({ from: 0, to: text.length, severity: 'error', message: `Unbalanced braces: ${Math.abs(braceCount)} ${braceCount > 0 ? 'missing' : 'extra'} }` });
  const lines = text.split('\n');
  lines.forEach((line, i) => {
    const trimmed = line.trim();
    if (trimmed && !/^[}\]{};,]/.test(trimmed) && !/[;{}]$/.test(trimmed) && !/^\s*\/\//.test(trimmed) && !/^\s*\*/.test(trimmed) && !/^\s*\?$/.test(trimmed)) {
      const from = view.state.doc.line(i + 1).to - 1;
      const to = view.state.doc.line(i + 1).to;
      diagnostics.push({ from, to, severity: 'info', message: 'Missing semicolon' });
    }
  });
  return diagnostics;
});

// Kotlin linter
export const kotlinLint = linter(view => {
  const text = view.state.doc.toString();
  const diagnostics = [];
  let braceCount = 0;
  for (let i = 0; i < text.length; i++) { if (text[i] === '{') braceCount++; else if (text[i] === '}') braceCount--; }
  if (braceCount !== 0) diagnostics.push({ from: 0, to: text.length, severity: 'error', message: `Unbalanced braces: ${Math.abs(braceCount)} ${braceCount > 0 ? 'missing' : 'extra'} }` });
  const lines = text.split('\n');
  lines.forEach((line, i) => {
    const trimmed = line.trim();
    if (trimmed && !/^[}\]{};,]/.test(trimmed) && !/[;{}]$/.test(trimmed) && !/^\s*\/\//.test(trimmed) && !/^\s*\*/.test(trimmed) && !/^\s*@/.test(trimmed)) {
      const from = view.state.doc.line(i + 1).to - 1;
      const to = view.state.doc.line(i + 1).to;
      diagnostics.push({ from, to, severity: 'info', message: 'Consider adding semicolon' });
    }
  });
  return diagnostics;
});

// HTML linter - tag matching, alt attributes
export const htmlLint = linter(view => {
  const text = view.state.doc.toString();
  const diagnostics = [];
  const stack = [];
  const tagRegex = /<\/?([a-z][a-z0-9]*)\b[^>]*>/gi;
  let match;
  while ((match = tagRegex.exec(text)) !== null) {
    const tag = match[1].toLowerCase();
    const isClosing = match[0].startsWith('</');
    const isSelfClosing = match[0].endsWith('/>') || ['br','hr','img','input','meta','link','area','base','col','embed','source','track','wbr'].includes(tag);
    const from = match.index;
    const to = match.index + match[0].length;
    if (isClosing) {
      if (stack.length === 0 || stack[stack.length - 1] !== tag) diagnostics.push({ from, to, severity: 'error', message: `Unexpected closing tag: </${tag}>` });
      else stack.pop();
    } else if (!isSelfClosing) stack.push(tag);
  }
  stack.forEach(tag => diagnostics.push({ from: text.length, to: text.length, severity: 'error', message: `Unclosed tag: <${tag}>` }));
  const imgRegex = /<img\b[^>]*>/gi;
  while ((match = imgRegex.exec(text)) !== null) {
    if (!match[0].includes('alt=')) diagnostics.push({ from: match.index, to: match.index + match[0].length, severity: 'warning', message: 'Missing alt attribute on <img>' });
  }
  return diagnostics;
});

// CSS linter
export const cssLint = linter(view => {
  const text = view.state.doc.toString();
  const diagnostics = [];
  const knownProperties = new Set(['color','background','background-color','border','margin','padding','width','height','display','position','top','left','right','bottom','font-size','font-weight','font-family','text-align','line-height','opacity','transform','transition','flex','grid','gap','justify-content','align-items','overflow','z-index','box-shadow','border-radius','cursor','visibility','white-space','text-decoration']);
  const propRegex = /([a-z-]+)\s*:/gi;
  let match;
  while ((match = propRegex.exec(text)) !== null) {
    const prop = match[1].toLowerCase();
    if (!knownProperties.has(prop) && !prop.startsWith('--') && !prop.startsWith('-webkit-') && !prop.startsWith('-moz-')) {
      const from = match.index;
      const to = match.index + match[0].length;
      diagnostics.push({ from, to, severity: 'warning', message: `Unknown CSS property: ${prop}` });
    }
  }
  const lines = text.split('\n');
  lines.forEach((line, i) => {
    if (line.trim().endsWith('}') || line.trim().endsWith('{') || line.trim().startsWith('@') || line.trim().startsWith('/*')) return;
    if (line.includes(':') && !line.trim().endsWith(';') && !line.trim().endsWith('{')) {
      const from = view.state.doc.line(i + 1).to - 1;
      const to = view.state.doc.line(i + 1).to;
      diagnostics.push({ from, to, severity: 'info', message: 'Missing semicolon' });
    }
  });
  return diagnostics;
});

// JSON linter - syntax validation
export const jsonLint = linter(view => {
  const text = view.state.doc.toString();
  const diagnostics = [];
  try { JSON.parse(text); }
  catch (e) {
    const match = e.message.match(/position (\d+)/);
    if (match) {
      const pos = parseInt(match[1], 10);
      const line = text.substring(0, pos).split('\n').length;
      const col = pos - text.lastIndexOf('\n', pos - 1);
      const from = view.state.doc.line(line).from + col;
      const to = from;
      diagnostics.push({ from, to, severity: 'error', message: e.message });
    }
  }
  return diagnostics;
});

// SQL linter
export const sqlLint = linter(view => {
  const text = view.state.doc.toString();
  const diagnostics = [];
  const lines = text.split('\n');
  lines.forEach((line, i) => {
    const trimmed = line.trim();
    if (trimmed && !/;$/.test(trimmed) && !/^\s*--/.test(trimmed) && !trimmed.endsWith('{') && !trimmed.endsWith(')') && !trimmed.match(/^(BEGIN|COMMIT|ROLLBACK|CREATE|DROP|ALTER|SELECT|INSERT|UPDATE|DELETE)\b/i)) {
      const from = view.state.doc.line(i + 1).to - 1;
      const to = view.state.doc.line(i + 1).to;
      diagnostics.push({ from, to, severity: 'info', message: 'Consider ending with semicolon' });
    }
  });
  return diagnostics;
});

// Markdown linter
export const mdLint = linter(view => {
  const text = view.state.doc.toString();
  const diagnostics = [];
  const linkRegex = /\[([^\]]+)\]\(([^)]+)\)/g;
  let match;
  while ((match = linkRegex.exec(text)) !== null) {
    if (!match[2].trim()) {
      const from = match.index;
      const to = match.index + match[0].length;
      diagnostics.push({ from, to, severity: 'warning', message: 'Empty link destination' });
    }
  }
  return diagnostics;
});

// YAML linter
export const yamlLint = linter(view => {
  const text = view.state.doc.toString();
  const diagnostics = [];
  const lines = text.split('\n');
  lines.forEach((line, i) => {
    const indent = line.match(/^(\s*)/)[1].length;
    if (indent % 2 !== 0 && line.trim()) {
      diagnostics.push({ from: view.state.doc.line(i + 1).from, to: view.state.doc.line(i + 1).from + indent, severity: 'warning', message: 'YAML indentation should be multiples of 2 spaces' });
    }
  });
  return diagnostics;
});

// XML linter
export const xmlLint = linter(view => {
  const text = view.state.doc.toString();
  const diagnostics = [];
  const stack = [];
  const tagRegex = /<\/?([a-zA-Z_:][\w:\-\.]*)\b[^>]*>/g;
  let match;
  while ((match = tagRegex.exec(text)) !== null) {
    const tag = match[1];
    const isClosing = match[0].startsWith('</');
    const isSelfClosing = match[0].endsWith('/>');
    const from = match.index;
    const to = match.index + match[0].length;
    if (isClosing) {
      if (stack.length === 0 || stack[stack.length - 1] !== tag) diagnostics.push({ from, to, severity: 'error', message: `Unexpected closing tag: </${tag}>` });
      else stack.pop();
    } else if (!isSelfClosing) stack.push(tag);
  }
  stack.forEach(tag => diagnostics.push({ from: text.length, to: text.length, severity: 'error', message: `Unclosed tag: <${tag}>` }));
  return diagnostics;
});

// Get linter for file type
export const getLinter = kind => {
  if (kind === 'js' || kind === 'ts' || kind === 'jsx' || kind === 'tsx') return jsLint;
  if (kind === 'py') return pythonLint;
  if (kind === 'java') return javaLint;
  if (kind === 'cpp' || kind === 'c' || kind === 'h' || kind === 'hpp') return cppLint;
  if (kind === 'cs') return csharpLint;
  if (kind === 'rs') return rustLint;
  if (kind === 'go') return goLint;
  if (kind === 'php') return phpLint;
  if (kind === 'kt') return kotlinLint;
  if (kind === 'html') return htmlLint;
  if (kind === 'css') return cssLint;
  if (kind === 'json') return jsonLint;
  if (kind === 'sql') return sqlLint;
  if (kind === 'md') return mdLint;
  if (kind === 'yaml') return yamlLint;
  if (kind === 'xml') return xmlLint;
  if (kind === 'rs') return rustLint;
  if (kind === 'go') return goLint;
  if (kind === 'php') return phpLint;
  if (kind === 'kt') return kotlinLint;
  return null;
};