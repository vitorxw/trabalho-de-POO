import { Cena } from './cena.js';
import { interpretar, executarLocal } from './engine.js';
import CODIGOS from './codigos.json';

const $ = (s, r = document) => r.querySelector(s);
const el = (tag, cls, txt) => { const e = document.createElement(tag); if (cls) e.className = cls; if (txt != null) e.textContent = txt; return e; };
const esperar = ms => new Promise(r => setTimeout(r, ms));
const fmt = n => Math.round(n).toLocaleString('pt-BR');
const telaEstreita = () => matchMedia('(max-width: 900px)').matches;

/* =========================================================
   Cena 3D e medidas
   ========================================================= */
const ultimo = {};
function atualizarHud(d) {
  const set = (id, v) => { if (ultimo[id] !== v) { ultimo[id] = v; $('#' + id).textContent = v; } };
  set('m-dist', fmt(d.dist) + ' cm');
  set('m-area', fmt(d.area) + ' cm²');
  set('m-alt', fmt(d.alt) + ' cm');
  set('m-dir', fmt(((d.h % 360) + 360) % 360) + '°');
  set('m-bat', d.bateria == null ? 'sem leitura' : d.bateria + '%');
  if (ultimo.estado !== d.estado) {
    ultimo.estado = d.estado;
    const p = $('#estado');
    p.textContent = d.estado;
    p.dataset.tom = /sem resposta|aguardando|n.o conclu|interrompida/i.test(d.estado) ? 'ruim' : /conclu/i.test(d.estado) ? 'bom' : d.voando ? 'voo' : 'neutro';
  }
  if (ultimo.bat !== d.bateria) {
    ultimo.bat = d.bateria;
    const b = $('#bat-barra');
    b.style.width = (d.bateria == null ? 0 : d.bateria) + '%';
    b.dataset.baixa = d.bateria != null && d.bateria < 30 ? '1' : '0';
  }
}

let cena;
try {
  cena = new Cena($('#cv'), atualizarHud);
} catch (e) {
  /* sem WebGL: terminais, relatório e resultado continuam funcionando */
  const aviso = el('div', 'sem3d', 'Este navegador não liberou o 3D (WebGL). Os comandos, o terminal e o resultado funcionam normalmente. Tente outro navegador ou ative a aceleração de hardware.');
  $('#cv').replaceWith(aviso);
  cena = { cancelar: false, bateria: null, est: null, area: 0, preparar() {}, mover: async () => {}, fim() {}, definirModo() {} };
}

/* =========================================================
   Comandos do professor (barra da esquerda)
   ========================================================= */
const TESTE1 = '"1","80","0","100","60","s" | java -cp out Main';
const SECOES = [
  {
    id: 'sdk', titulo: 'Comandos do SDK do Tello',
    sub: 'Tabela do enunciado: cada operação Java vira um comando de texto enviado por UDP ao drone, que responde ok.',
    itens: [
      { id: 'conectar', tag: 'conectar()', titulo: 'Conectar', sdk: 'command', resp: 'ok', codigo: 'conectar',
        desc: 'Primeiro comando da missão. Ativa o modo SDK do Tello.', comando: 'command', espera: 'sucesso' },
      { id: 'bateria', tag: 'consultarBateria()', titulo: 'Consultar a bateria', sdk: 'battery?', resp: 'valor em %, como 75', codigo: 'bateria',
        desc: 'Lê a carga antes de decolar. O Tello responde só o número.', comando: 'command\nbattery?', espera: 'sucesso' },
      { id: 'decolar', tag: 'decolar()', titulo: 'Decolar', sdk: 'takeoff', resp: 'ok', codigo: 'decolar',
        desc: 'Sobe até a altura de voo. O land no final do teste pousa o drone de novo.', comando: 'command\ntakeoff\nland', espera: 'sucesso' },
      { id: 'avancar', tag: 'avancar(60)', titulo: 'Avançar', sdk: 'forward 60', resp: 'ok', codigo: 'avancar',
        desc: 'Anda para frente de 20 a 500 cm. Fora disso a classe Avancar recusa o valor.', comando: 'command\ntakeoff\nforward 60\nland', espera: 'sucesso' },
      { id: 'girar', tag: 'girarDireita(90)', titulo: 'Girar à direita', sdk: 'cw 90', resp: 'ok', codigo: 'girar',
        desc: 'Gira no sentido horário de 1 a 360 graus.', comando: 'command\ntakeoff\ncw 90\nland', espera: 'sucesso' },
      { id: 'pousar', tag: 'pousar()', titulo: 'Pousar', sdk: 'land', resp: 'ok', codigo: 'pousar',
        desc: 'Desce e desliga os motores. Também é usado no pouso de emergência.', comando: 'command\ntakeoff\nland', espera: 'sucesso' },
      { id: 'udp', tag: 'UDP', titulo: 'Missão completa em comandos do SDK', codigo: 'udp',
        desc: 'É exatamente o que a classe DroneTello envia por UDP para 192.168.10.1, porta 8889, esperando a resposta de cada comando antes do próximo.',
        comando: 'command\nbattery?\ntakeoff\nforward 100\ncw 90\nforward 60\ncw 90\nforward 100\ncw 90\nforward 60\ncw 90\nland', espera: 'sucesso' }
    ]
  },
  {
    id: 'testes', titulo: 'Testes do enunciado',
    sub: 'Os mesmos testes do documento de testes. A linha roda no PowerShell, na pasta do projeto, e aqui no site.',
    itens: [
      { id: 'inicio', tag: 'Início', titulo: 'Compilar o programa', codigo: 'inicio',
        desc: 'Compila todas as classes para a pasta out. Rode uma vez no PowerShell antes dos testes.', comando: 'javac -encoding UTF-8 -d out src/*.java', soCopiar: true },
      { id: 't1', tag: 'Teste 1', titulo: 'Missão válida', codigo: 't1', comando: TESTE1, espera: 'sucesso',
        desc: 'Bateria simulada de 80% e percurso de 100 por 60 centímetros.',
        esperado: 'Percorre 320 cm, volta à posição e à orientação iniciais e termina no solo.' },
      { id: 't2', tag: 'Teste 2', titulo: 'Distância inválida', codigo: 't2', comando: '"1","80","0","100","10" | java -cp out Main', espera: 'recusa-medida',
        desc: 'Um lado de 10 centímetros.',
        esperado: 'O programa diz qual medida corrigir e impede a decolagem.' },
      { id: 't3', tag: 'Teste 3', titulo: 'Bateria com 29%', codigo: 't3', comando: '"1","29","0","100","60","s" | java -cp out Main', espera: 'recusa-bateria',
        desc: 'Abaixo do mínimo de 30% definido no enunciado.',
        esperado: 'A missão é recusada e o motivo aparece no relatório.' },
      { id: 't4', tag: 'Teste 4', titulo: 'Bateria com 30%', codigo: 't4', comando: '"1","30","0","100","60","s" | java -cp out Main', espera: 'sucesso',
        desc: 'Exatamente o mínimo. O DroneSimulado permite configurar a bateria inicial.',
        esperado: 'A missão é permitida e executada até o fim.' },
      { id: 't5', tag: 'Teste 5', titulo: 'Falha durante o voo', codigo: 't5', comando: '"1","80","2","100","60","s" | java -cp out Main', espera: 'falha-tratada',
        desc: 'O simulador deixa o segundo avanço sem resposta.',
        esperado: 'Registra o avanço como não confirmado, não repete o comando, interrompe o percurso, tenta pousar e registra se o pouso foi confirmado.' },
      { id: 't6', tag: 'Teste 6', titulo: 'Todos os testes automáticos', codigo: 't6', comando: 'java -cp out Testes', espera: 'suite',
        desc: 'Roda de uma vez os cenários do enunciado e a comunicação UDP com um Tello falso.',
        esperado: 'Todas as linhas aparecem como PASSOU.' },
      { id: 't7', tag: 'Teste 7', titulo: 'Missão com o drone real', codigo: 't7', real: true,
        desc: 'No computador ligado ao Wi-Fi do Tello: primeiro o programa, depois os valores, um por vez. O 2 escolhe o drone real, o 150 é o lado máximo e o s confirma.',
        blocos: [
          { rot: 'No PowerShell, primeiro este comando', c: 'java -cp out Main', soCopiar: true },
          { rot: 'Depois os valores, um por vez', c: '2\n150\n100\n60\ns', soCopiar: true },
          { rot: 'Aqui no site, com um Tello simulado', c: '"2","150","100","60","s" | java -cp out Main', espera: 'sucesso' }
        ],
        esperado: 'O drone faz o retângulo de 100 por 60 e pousa.' },
      { id: 't8', tag: 'Teste 8', titulo: 'Medida inválida no modo real', codigo: 't8', comando: '"2","150","200","60" | java -cp out Main', espera: 'recusa-medida',
        desc: 'Um lado de 200 cm com limite de 150 cm definido pelo professor.',
        esperado: 'A medida é recusada antes de qualquer comando ir ao drone. O drone não decola.' }
    ]
  }
];

/* comando normalizado -> o que se espera dele */
const norma = t => t.replace(/\r/g, '').split('\n').map(s => s.trim()).filter(Boolean).join('\n').replace(/\s+/g, ' ').trim().toLowerCase();
const ESPERADOS = new Map();
for (const s of SECOES) for (const it of s.itens) {
  const blocos = it.blocos || [{ c: it.comando, espera: it.espera, soCopiar: it.soCopiar }];
  for (const b of blocos) if (!b.soCopiar && b.espera && !ESPERADOS.has(norma(b.c))) ESPERADOS.set(norma(b.c), { item: it, espera: b.espera });
}

/* realce simples de sintaxe Java */
const PALAVRAS = new Set('abstract boolean break byte case catch char class continue default do double else enum extends final finally float for if implements import instanceof int interface long new null package private protected public return short static super switch this throw throws true false try var void while'.split(' '));
const TOKEN = /(\/\*[\s\S]*?\*\/|\/\/[^\n]*)|("(?:[^"\\\n]|\\.)*"|'(?:[^'\\\n]|\\.)*')|(@[A-Za-z]\w*)|(\b\d+(?:\.\d+)?\b)|(\b[A-Za-z_]\w*\b)/g;
function realcar(codigo) {
  const frag = document.createDocumentFragment();
  let i = 0;
  for (const m of codigo.matchAll(TOKEN)) {
    if (m.index > i) frag.append(codigo.slice(i, m.index));
    let cls = null;
    if (m[1]) cls = 'j-com';
    else if (m[2]) cls = 'j-str';
    else if (m[3]) cls = 'j-ann';
    else if (m[4]) cls = 'j-num';
    else if (PALAVRAS.has(m[5])) cls = 'j-kw';
    else if (/^[A-Z]/.test(m[5])) cls = 'j-tipo';
    frag.append(cls ? el('span', cls, m[0]) : m[0]);
    i = m.index + m[0].length;
  }
  if (i < codigo.length) frag.append(codigo.slice(i));
  return frag;
}

async function copiar(texto, btn) {
  let ok = false;
  try { await navigator.clipboard.writeText(texto); ok = true; } catch { /* plano B abaixo */ }
  if (!ok) {
    const ta = document.createElement('textarea');
    ta.value = texto; ta.style.cssText = 'position:fixed;opacity:0';
    document.body.appendChild(ta); ta.select();
    try { ok = document.execCommand('copy'); } catch { ok = false; }
    ta.remove();
  }
  const antes = btn.dataset.rot || btn.textContent;
  btn.dataset.rot = antes;
  btn.textContent = ok ? 'Copiado' : 'Selecione e copie';
  btn.classList.toggle('copiado', ok);
  setTimeout(() => { btn.textContent = antes; btn.classList.remove('copiado'); }, 1400);
}

function marcarCartao(id) {
  document.querySelectorAll('.cartao').forEach(c => { c.dataset.ativo = id && c.id === 'c-' + id ? '1' : '0'; });
}
function colarNaEntrada(texto) {
  $('#entrada').value = texto;
  atualizarDica();
}
function irParaPalco() {
  if (telaEstreita()) $('#vista').scrollIntoView({ behavior: 'smooth', block: 'start' });
}

function montarLista() {
  const lista = $('#lista');
  const nav = $('#atalhos');
  for (const s of SECOES) {
    const a = el('a', null, s.titulo);
    a.href = '#s-' + s.id;
    nav.append(a);
    const sec = el('section', 'secao');
    sec.id = 's-' + s.id;
    sec.append(el('h3', null, s.titulo), el('p', null, s.sub));
    for (const it of s.itens) {
      const c = el('article', 'cartao');
      c.id = 'c-' + it.id;
      const h = el('h4');
      h.append(el('span', 'tag', it.tag), document.createTextNode(it.titulo));
      c.append(h);
      if (it.sdk) {
        const sdk = el('div', 'sdk');
        const a1 = el('span'); a1.append('comando do SDK ', el('b', null, it.sdk));
        const a2 = el('span'); a2.append('resposta ', el('b', null, it.resp));
        sdk.append(a1, a2);
        c.append(sdk);
      }
      c.append(el('p', null, it.desc));
      if (it.real) c.append(el('div', 'aviso', 'O drone de verdade só recebe comandos pelo programa Java no computador ligado ao Wi-Fi dele. Aqui no site o modo 2 usa um Tello simulado.'));
      if (it.esperado) c.append(el('div', 'esperado', 'Resultado esperado: ' + it.esperado));

      /* código Java */
      const blocosCod = CODIGOS[it.codigo] || [];
      if (blocosCod.length) {
        const det = el('details', 'codigo');
        det.open = true;
        det.append(el('summary', null, 'Código Java · ' + [...new Set(blocosCod.map(b => b.arquivo))].join(', ')));
        for (const b of blocosCod) {
          const arq = el('div', 'arquivo');
          const nome = el('div', 'arquivo-nome');
          nome.append(el('span', null, 'src/' + b.arquivo));
          arq.append(nome);
          const pre = el('pre');
          pre.append(realcar(b.codigo));
          arq.append(pre);
          det.append(arq);
        }
        c.append(det);
      }

      /* comando para copiar */
      const blocos = it.blocos || [{ rot: it.soCopiar ? 'Comando para o PowerShell' : 'Comando para testar', c: it.comando, soCopiar: it.soCopiar }];
      for (const b of blocos) {
        c.append(el('div', 'rot', b.rot));
        c.append(el('pre', 'comando', b.c));
        const ac = el('div', 'acoes');
        const bc = el('button', 'btn', 'Copiar');
        bc.type = 'button';
        bc.addEventListener('click', () => copiar(b.c, bc));
        ac.append(bc);
        if (!b.soCopiar) {
          const bp = el('button', 'btn', 'Colar na entrada');
          bp.type = 'button';
          bp.addEventListener('click', () => { colarNaEntrada(b.c); marcarCartao(it.id); $('#entrada').focus({ preventScroll: true }); });
          const be = el('button', 'btn prim', '▶ Executar');
          be.type = 'button';
          be.addEventListener('click', () => { colarNaEntrada(b.c); marcarCartao(it.id); irParaPalco(); executar(b.c); });
          ac.append(bp, be);
        }
        c.append(ac);
      }
      sec.append(c);
    }
    lista.append(sec);
  }
}

/* =========================================================
   Terminal de saída
   ========================================================= */
const term = {
  el: $('#term'),
  limpar() { this.el.innerHTML = ''; },
  rolar() { this.el.scrollTop = this.el.scrollHeight; },
  linha(txt, cls = '') { this.el.appendChild(el('span', 'l ' + cls, txt)); this.rolar(); },
  pergunta(texto, valor) {
    const d = el('span', 'l pergunta');
    d.append(texto, el('span', 'v', valor));
    this.el.appendChild(d); this.rolar();
  },
  relatorio(l) {
    const d = el('span', 'l');
    const r = l[3];
    const cls = /^(RECUSADA|CANCELADA)/.test(r) ? 'r-av' : /^(ERRO|FALHA|NAO CONFIRMAD)/.test(r) ? 'r-er' : 'r-ok';
    d.append(el('span', 'hora', l[0] + ';'), l[1] + ';' + l[2] + ';', el('span', cls, r));
    this.el.appendChild(d); this.rolar();
  }
};

function agora() {
  const d = new Date(), p = n => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`;
}

/* =========================================================
   Resultado
   ========================================================= */
function mostrarResultado({ tom, titulo, texto, selo, confere }) {
  const r = $('#resultado');
  r.dataset.tom = tom;
  $('#res-ic').textContent = { ok: '✓', warn: '!', bad: '✕', run: '▶', espera: '…' }[tom] || '•';
  $('#res-titulo').textContent = titulo;
  $('#res-texto').textContent = texto;
  const s = $('#res-selo');
  s.hidden = !selo;
  if (selo) { s.textContent = selo; s.dataset.confere = confere ? 'sim' : 'nao'; }
}
let timerAviso;
function aviso3d(tom, texto) {
  const a = $('#aviso3d');
  a.dataset.tom = tom;
  $('#aviso3d-ic').textContent = { ok: '✓', warn: '!', bad: '✕' }[tom] || '•';
  $('#aviso3d-txt').textContent = texto;
  a.dataset.on = '1';
  clearTimeout(timerAviso);
  timerAviso = setTimeout(() => { a.dataset.on = '0'; }, 4200);
}

const MOVE = ['takeoff', 'land', 'forward', 'back', 'left', 'right', 'up', 'down', 'cw', 'ccw'];
const DESLOCA = ['forward', 'back', 'left', 'right'];

/* lê os passos e diz, em português, o que aconteceu */
function avaliar(i, steps) {
  const rel = steps.filter(s => s.t === 'rel').map(s => s.l);
  const outs = steps.filter(s => s.t === 'out').map(s => s.text);
  const movs = steps.filter(s => s.t === 'mov');
  const fim = steps.find(s => s.t === 'fim');
  const confirmados = movs.filter(m => m.r !== null && /^(ok|\d+)$/i.test(m.r));
  const dist = confirmados.filter(m => DESLOCA.includes(m.cmd.split(' ')[0])).reduce((a, m) => a + (+m.cmd.split(' ')[1] || 0), 0);
  const area = cena.area || 0;
  const noSolo = !(cena.est && cena.est.voando);
  const naBase = cena.est ? Math.hypot(cena.est.x, cena.est.y) < 2 : true;
  const resumoVoo = () => {
    const p = [movs.length === 1 ? `${confirmados.length} de 1 comando confirmado pelo drone` : `${confirmados.length} de ${movs.length} comandos confirmados pelo drone`];
    if (dist) p.push(`${fmt(dist)} cm percorridos`);
    if (area > 0 && naBase && dist) p.push(`área de ${fmt(area)} cm²`);
    return p.join(', ') + '.';
  };

  if (i.tipo === 'compilar') return { cat: 'info', tom: 'warn', titulo: 'Comando do PowerShell', texto: 'O javac compila as classes no computador. Não há voo para mostrar: execute um dos testes.' };

  if (i.tipo === 'suite') {
    const passou = outs.filter(t => /PASSOU/.test(t)).length;
    const falhou = outs.filter(t => /FALHOU/.test(t)).length;
    if (!falhou && passou) return { cat: 'suite', tom: 'ok', titulo: 'Todos os testes passaram', texto: `${passou} verificações com PASSOU e nenhuma falha.` };
    return { cat: 'suite-falhou', tom: 'bad', titulo: 'Algum teste falhou', texto: `${passou} passaram e ${falhou} falharam. Veja o terminal de saída.` };
  }

  if (i.tipo === 'sdk') {
    const erroLinha = outs.find(t => /^linha \d+:/.test(t));
    if (erroLinha) return { cat: 'invalido', tom: 'bad', titulo: 'Comando inválido', texto: erroLinha.replace(/\s+\(/, ' (') + '. Nada foi enviado ao drone.' };
    const ruim = movs.find(m => !/^(ok|\d+)$/i.test(m.r ?? ''));
    if (ruim) return { cat: 'falha', tom: 'bad', titulo: 'O drone recusou um comando', texto: `${ruim.cmd} respondeu ${ruim.r}. Os comandos seguintes não foram enviados.` };
    const bat = movs.find(m => m.cmd === 'battery?');
    const extra = bat ? ` Bateria em ${bat.r}%.` : '';
    const aindaNoAr = outs.some(t => /ainda está no ar/.test(t));
    return {
      cat: 'sucesso', tom: 'ok', titulo: 'Comando executado com sucesso',
      texto: `Todos os comandos responderam ok: ${resumoVoo()}${extra}` + (aindaNoAr ? ' O drone ficou no ar.' : (movs.some(m => m.cmd === 'takeoff') ? ' O drone terminou no solo.' : ''))
    };
  }

  /* programa Main */
  if (outs.some(t => /^Faltou um valor/.test(t))) return { cat: 'incompleto', tom: 'warn', titulo: 'Faltam valores no comando', texto: outs.find(t => /^Faltou um valor/.test(t)) };
  const val = rel.find(l => l[0] === 'Validacao');
  if (val) return { cat: 'recusa-medida', tom: 'warn', titulo: 'Comando recusado na validação', texto: val[2].replace(/^RECUSADA: /, '') + '. O drone não decolou.' };
  const canc = rel.find(l => l[0] === 'Missao' && /^CANCELADA/.test(l[2]));
  if (canc) return { cat: 'cancelada', tom: 'warn', titulo: 'Missão cancelada pelo operador', texto: 'A decolagem não foi confirmada, então nenhum comando de voo foi enviado.' };
  const bat = rel.find(l => l[0] === 'Missao' && /^RECUSADA: bateria/.test(l[2]));
  if (bat) return { cat: 'recusa-bateria', tom: 'warn', titulo: 'Missão recusada pela bateria', texto: bat[2].replace(/^RECUSADA: bateria/, 'Bateria de') + '. O drone não decolou e o motivo está no relatório.' };
  const prep = rel.find(l => l[0] === 'Preparacao');
  if (prep) return { cat: 'erro', tom: 'bad', titulo: 'Falha na preparação', texto: prep[2] };
  const nc = rel.find(l => /^NAO CONFIRMADA/.test(l[2]));
  const pouso = rel.find(l => l[0] === 'PousoDeEmergencia');
  if (nc) return {
    cat: 'falha-tratada', tom: pouso && pouso[2] === 'CONFIRMADO' ? 'warn' : 'bad', titulo: 'Falha de comunicação tratada',
    texto: `${nc[0]} ${nc[1]} ficou sem resposta e não foi repetido. O percurso foi interrompido e o pouso de emergência foi ${pouso && pouso[2] === 'CONFIRMADO' ? 'confirmado' : 'não confirmado'}.`
  };
  const erro = rel.find(l => /^ERRO/.test(l[2]));
  if (erro) return { cat: 'erro', tom: 'bad', titulo: 'O drone recusou uma ação', texto: `${erro[0]} ${erro[1]}: ${erro[2]}.` };
  if (fim && fim.ok === true) {
    const volta = naBase && noSolo ? ' Voltou à base, na orientação inicial, e pousou.' : '';
    return { cat: 'sucesso', tom: 'ok', titulo: 'Comando executado com sucesso', texto: `Missão concluída: ${resumoVoo()}${volta}` };
  }
  return { cat: 'erro', tom: 'bad', titulo: 'A missão não foi concluída', texto: 'Veja o terminal de saída.' };
}

/* compara com o resultado que o enunciado pede, quando o comando é um dos da lista */
function conferir(texto, r) {
  const e = ESPERADOS.get(norma(texto));
  if (!e) return r;
  const ok = e.espera === r.cat;
  const teste = e.item.tag.startsWith('Teste');
  if (teste) {
    if (ok) return { ...r, tom: 'ok', titulo: `${e.item.tag} aprovado: ${r.titulo.charAt(0).toLowerCase()}${r.titulo.slice(1)}`, selo: 'Confere com o enunciado', confere: true };
    return { ...r, selo: `${e.item.tag}: diferente do esperado`, confere: false };
  }
  return { ...r, selo: ok ? 'Confere com o esperado' : 'Diferente do esperado', confere: ok };
}

/* =========================================================
   Execução
   ========================================================= */
const est = { rodando: false, parar: false, linhasRel: [] };

async function tocar(steps) {
  const fator = +$('#velocidade').value;
  const verCmds = $('#ver-cmds').checked;
  const total = steps.filter(s => s.t === 'mov').length;
  let feitos = 0;
  $('#m-etapa').textContent = '0 de ' + total;
  const pausa = ms => (fator ? esperar(ms / fator) : Promise.resolve());
  cena.cancelar = false;
  for (const s of steps) {
    if (est.parar) break;
    switch (s.t) {
      case 'out': term.linha(s.text, s.cls || ''); await pausa(70); break;
      case 'pergunta': term.pergunta(s.texto, s.valor); await pausa(110); break;
      case 'rel': {
        const l = [agora(), ...s.l];
        est.linhasRel.push(l);
        term.relatorio(l);
        await pausa(90);
        break;
      }
      case 'plano': cena.preparar(s.pts); await pausa(250); break;
      case 'bat': cena.bateria = s.v; break;
      case 'mov': {
        if (verCmds) term.linha('  → ' + s.cmd + ' · ' + (s.r === null ? 'sem resposta' : s.r), 'cmd');
        mostrarResultado({ tom: 'run', titulo: 'Executando no drone…', texto: `Comando ${feitos + 1} de ${total}: ${s.cmd}` });
        await cena.mover(s.cmd, s.r, s.espera, fator);
        if (s.r !== null) {
          feitos++;
          $('#m-etapa').textContent = feitos + ' de ' + total;
        }
        break;
      }
      case 'fim': cena.fim(s.ok); break;
      default: break;
    }
  }
}

const RETANGULO = [[0, 0], [100, 0], [100, 60], [0, 60], [0, 0]];

async function executar(texto) {
  if (est.rodando) return;
  const i = interpretar(texto);
  if (i.tipo === 'vazio') {
    mostrarResultado({ tom: 'warn', titulo: 'O terminal de entrada está vazio', texto: 'Cole um comando da lista da esquerda ou escreva um.' });
    $('#entrada').focus();
    return;
  }
  est.rodando = true; est.parar = false; est.linhasRel = [];
  $('#parar').disabled = false;
  $('#executar').disabled = true;
  $('#copiar-rel').disabled = true;
  term.limpar();
  term.linha('PS C:\\trabalho-de-POO> ' + texto.trim().split('\n').join('\n>> '), 'in');
  mostrarResultado({ tom: 'run', titulo: 'Executando…', texto: 'Lendo o comando e montando a missão.' });
  let steps;
  try {
    steps = await obterPassos(i);
  } catch (e) {
    term.linha('Erro inesperado: ' + e.message, 'err');
    steps = [];
  }
  if (!steps.some(s => s.t === 'plano')) cena.preparar(RETANGULO);
  cena.bateria = null;
  try { await tocar(steps); } catch (e) { term.linha('Erro na reprodução: ' + e.message, 'err'); }
  if (est.parar) {
    term.linha('Interrompido.', 'dica');
    mostrarResultado({ tom: 'warn', titulo: 'Execução interrompida', texto: 'Você parou a reprodução antes do fim.' });
  } else {
    const r = conferir(texto, avaliar(i, steps));
    mostrarResultado(r);
    if (i.tipo !== 'compilar') aviso3d(r.tom, r.titulo.split(':')[0]);
  }
  est.rodando = false;
  $('#parar').disabled = true;
  $('#executar').disabled = false;
  $('#copiar-rel').disabled = !est.linhasRel.length;
}

/* back end em Java (ServidorTello) */
const srv = { base: '', ativo: false };
async function obterPassos(i) {
  if (srv.ativo && (i.tipo === 'main' || i.tipo === 'sdk' || i.tipo === 'suite')) {
    try {
      const r = await fetch(srv.base + '/api/missao', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(i) });
      if (!r.ok) throw new Error('HTTP ' + r.status);
      return (await r.json()).passos;
    } catch {
      term.linha('O back end Java não respondeu. Usando o motor do navegador, com a mesma lógica.', 'dica');
      definirMotor(false, '');
    }
  }
  return executarLocal(i);
}
function definirMotor(ativo, info) {
  srv.ativo = ativo;
  const c = $('#chip-motor');
  c.dataset.on = ativo ? '1' : '0';
  $('#txt-motor').textContent = ativo ? 'Back end Java ligado' : 'Motor no navegador';
  c.title = ativo ? info : 'A simulação roda no navegador, com a mesma lógica das classes Java.';
}
async function sondarServidor(base) {
  try {
    const r = await fetch(base + '/api/saude', { signal: AbortSignal.timeout(8000) });
    if (!r.ok) throw new Error();
    const j = await r.json();
    srv.base = base;
    definirMotor(true, j.servidor + ' · Java ' + j.java);
    return true;
  } catch { return false; }
}

/* =========================================================
   Entrada
   ========================================================= */
function descrever(i) {
  switch (i.tipo) {
    case 'vazio': return 'Cole um comando e aperte <b>Executar</b> (ou Ctrl + Enter).';
    case 'suite': return 'Reconheci <b>os testes automáticos</b> (classe Testes).';
    case 'compilar': return 'Reconheci o <b>javac</b>, que compila o programa no PowerShell.';
    case 'sdk': return `Reconheci <b>${i.linhas.length} comando${i.linhas.length > 1 ? 's' : ''} do SDK</b> do Tello, um por linha.`;
    case 'main': {
      const n = i.tokens.length;
      if (!n) return 'Reconheci o <b>programa Main</b> sem valores. Use uma linha da lista ou o formulário.';
      const modo = i.tokens[0] === '1' ? 'simulado' : i.tokens[0] === '2' ? 'Tello (simulado aqui)' : 'inválido';
      return `Reconheci o <b>programa Main</b> com ${n} valor${n > 1 ? 'es' : ''}, modo ${modo}.`;
    }
  }
  return '';
}
function atualizarDica() { $('#dica').innerHTML = descrever(interpretar($('#entrada').value)); }

function atualizarForm() {
  const m = $('#f-modo').value;
  $('#f-max-l').hidden = m !== '2';
  $('#f-bat-l').hidden = m !== '1';
  $('#f-falha-l').hidden = m !== '1';
}
function gerarLinha() {
  const m = $('#f-modo').value;
  const v = [m];
  if (m === '1') v.push($('#f-bat').value, $('#f-falha').value);
  else v.push($('#f-max').value);
  v.push($('#f-comp').value, $('#f-larg').value, $('#f-conf').value);
  return v.map(x => '"' + String(x).trim() + '"').join(',') + ' | java -cp out Main';
}

/* =========================================================
   Eventos
   ========================================================= */
$('#executar').addEventListener('click', () => { irParaPalco(); executar($('#entrada').value); });
$('#entrada').addEventListener('input', () => { atualizarDica(); marcarCartao(null); });
$('#entrada').addEventListener('keydown', e => { if (e.key === 'Enter' && (e.ctrlKey || e.metaKey)) { e.preventDefault(); executar($('#entrada').value); } });
$('#limpar').addEventListener('click', () => { colarNaEntrada(''); marcarCartao(null); $('#entrada').focus(); });
$('#f-modo').addEventListener('change', atualizarForm);
$('#gerar').addEventListener('click', () => { const l = gerarLinha(); colarNaEntrada(l); irParaPalco(); executar(l); });
$('#parar').addEventListener('click', () => { est.parar = true; cena.cancelar = true; });
$('#copiar-rel').addEventListener('click', e => copiar(['horario;acao;parametro;resultado', ...est.linhasRel.map(l => l.join(';'))].join('\n'), e.currentTarget));
for (const b of document.querySelectorAll('[data-cam]')) {
  b.addEventListener('click', () => {
    document.querySelectorAll('[data-cam]').forEach(x => x.setAttribute('aria-pressed', String(x === b)));
    cena.definirModo(b.dataset.cam);
  });
}
$('#srv-testar').addEventListener('click', async () => {
  const u = $('#srv-url').value.trim().replace(/\/$/, '');
  const ok = await sondarServidor(u);
  $('#srv-msg').textContent = ok ? 'Servidor encontrado.' : 'Não encontrei o servidor nesse endereço.';
});

montarLista();
atualizarForm();
atualizarDica();
definirMotor(false, '');
/* a página entregue pelo ServidorTello (no computador ou na Vercel) usa o back end Java */
if (document.querySelector('meta[name=motor]')?.content === 'java') sondarServidor('');
window.__site = { cena, executar, interpretar, executarLocal, est, srv, avaliar };
