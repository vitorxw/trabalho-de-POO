/* Junta o site em um único index.html. Rode: node build.mjs [pasta-dos-java] [arquivo-de-saida] */
import { build } from 'esbuild';
import { execFileSync } from 'child_process';
import fs from 'fs';
const [, , pastaJava, saida = '../index.html'] = process.argv;
execFileSync(process.execPath, ['gerar-codigos.mjs', ...(pastaJava ? [pastaJava] : [])], { stdio: 'inherit' });
const r = await build({ entryPoints: ['src/main.js'], bundle: true, minify: true, format: 'iife', write: false, target: 'es2020', legalComments: 'none', loader: { '.json': 'json' } });
const js = r.outputFiles[0].text.replace(/<\/script>/gi, '<\\/script>');
const tpl = fs.readFileSync('src/index.template.html', 'utf8');
const html = tpl.replace('/*SCRIPT*/', () => js);
fs.mkdirSync(saida.replace(/[^/]*$/, '') || '.', { recursive: true });
fs.writeFileSync(saida, html);
console.log('ok', saida, (html.length / 1024).toFixed(0) + ' KiB');
