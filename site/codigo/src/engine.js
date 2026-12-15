/* Motor da missão: reproduz o programa Java do trabalho e devolve uma lista de passos.
   O mesmo formato de passos é devolvido pelo back end em Java (ServidorTello). */

export class Invalido extends Error {}
export class FalhaDrone extends Error {}
export class FalhaComunicacao extends FalhaDrone {}
class Faltou extends Error {}
const exigir = (c, m) => { if (!c) throw new FalhaDrone(m); };

/* ---------- ações de voo ---------- */
class AcaoDeVoo {
  nome() { return this.constructor.NOME; }
  parametro() { return '-'; }
  toString() { return this.nome() + ' ' + this.parametro(); }
}
class Decolar extends AcaoDeVoo { static NOME = 'Decolar'; executar(d) { d.decolar(); } comando() { return 'takeoff'; } }
class Pousar extends AcaoDeVoo { static NOME = 'Pousar'; executar(d) { d.pousar(); } comando() { return 'land'; } }
class Avancar extends AcaoDeVoo {
  static NOME = 'Avancar';
  constructor(cm) {
    super();
    if (cm < 20 || cm > 500) throw new Invalido('Distância deve ser de 20 a 500 cm: ' + cm);
    this.cm = cm;
  }
  executar(d) { d.avancar(this.cm); }
  parametro() { return this.cm + ' cm'; }
  comando() { return 'forward ' + this.cm; }
}
class GirarDireita extends AcaoDeVoo {
  static NOME = 'GirarDireita';
  constructor(graus) {
    super();
    if (graus < 1 || graus > 360) throw new Invalido('Giro deve ser de 1 a 360 graus: ' + graus);
    this.graus = graus;
  }
  executar(d) { d.girarDireita(this.graus); }
  parametro() { return this.graus + ' graus'; }
  comando() { return 'cw ' + this.graus; }
}

/* ---------- plano (rota prevista) ---------- */
const DIR = { forward: 0, back: 180, right: 90, left: -90 };
const rad = g => g * Math.PI / 180;
export function planoDe(cmds) {
  let x = 0, y = 0, h = 0;
  const pts = [[0, 0]];
  for (const c of cmds) {
    const [k, v] = c.split(' ');
    const n = +v;
    if (k in DIR) { const d = h + DIR[k]; x += n * Math.cos(rad(d)); y += n * Math.sin(rad(d)); pts.push([x, y]); }
    else if (k === 'cw') h += n;
    else if (k === 'ccw') h -= n;
  }
  return pts;
}

/* ---------- missão ---------- */
class Missao {
  static BATERIA_MINIMA = 30;
  constructor(acoes) { this.acoes = Object.freeze([...acoes]); }
  static retangulo(comprimento, largura, maximo) {
    Missao.validar('comprimento', comprimento, maximo);
    Missao.validar('largura', largura, maximo);
    const a = [new Decolar()];
    for (let metade = 0; metade < 2; metade++)
      a.push(new Avancar(comprimento), new GirarDireita(90), new Avancar(largura), new GirarDireita(90));
    a.push(new Pousar());
    return new Missao(a);
  }
  static validar(lado, valor, maximo) {
    const limite = Math.min(maximo, 500);
    if (valor < 20 || valor > limite)
      throw new Invalido(`Corrija a medida ${lado}: ${valor} cm (permitido de 20 a ${limite} cm)`);
  }
  comandos() { return ['command', ...this.acoes.map(a => a.comando())]; }

  executar(drone, rel) {
    try {
      drone.conectar();
      rel('Conectar', '-', 'OK');
      const bateria = drone.consultarBateria();
      rel('ConsultarBateria', '-', bateria + '%');
      if (bateria < Missao.BATERIA_MINIMA) {
        rel('Missao', '-', `RECUSADA: bateria ${bateria}% abaixo de ${Missao.BATERIA_MINIMA}%`);
        return false;
      }
    } catch (e) {
      if (!(e instanceof FalhaDrone)) throw e;
      rel('Preparacao', '-', 'FALHA: ' + e.message);
      return false;
    }
    for (const acao of this.acoes) {
      try {
        acao.executar(drone);
        rel(acao.nome(), acao.parametro(), 'OK');
      } catch (e) {
        if (!(e instanceof FalhaDrone)) throw e;
        const tipo = e instanceof FalhaComunicacao ? 'NAO CONFIRMADA: ' : 'ERRO: ';
        rel(acao.nome(), acao.parametro(), tipo + e.message);
        this.pousoDeEmergencia(drone, rel);
        return false;
      }
    }
    return true;
  }
  pousoDeEmergencia(drone, rel) {
    try {
      new Pousar().executar(drone);
      rel('PousoDeEmergencia', '-', 'CONFIRMADO');
    } catch (e) {
      if (!(e instanceof FalhaDrone)) throw e;
      rel('PousoDeEmergencia', '-', 'NAO CONFIRMADO: ' + e.message);
    }
  }
}

/* ---------- drones ---------- */
class DroneSimulado {
  constructor(S, bateria, avancoSemResposta) {
    if (bateria < 0 || bateria > 100) throw new Invalido('Bateria deve ser de 0 a 100');
    this.S = S; this.bateria = bateria; this.falha = avancoSemResposta;
    this.avancos = 0; this.conectado = false; this.voando = false;
  }
  mov(cmd, r = 'ok') { this.S.push({ t: 'mov', cmd, r }); }
  conectar() { this.conectado = true; this.mov('command'); }
  consultarBateria() {
    exigir(this.conectado, 'não conectado');
    this.S.push({ t: 'bat', v: this.bateria });
    this.mov('battery?', String(this.bateria));
    return this.bateria;
  }
  decolar() { exigir(this.conectado && !this.voando, 'não é possível decolar'); this.voando = true; this.mov('takeoff'); }
  avancar(cm) {
    exigir(this.voando, 'drone no solo');
    if (++this.avancos === this.falha) {
      this.S.push({ t: 'mov', cmd: 'forward ' + cm, r: null, espera: 1400 });
      throw new FalhaComunicacao('sem resposta (simulada)');
    }
    this.mov('forward ' + cm);
  }
  girarDireita(g) { exigir(this.voando, 'drone no solo'); this.mov('cw ' + g); }
  pousar() { exigir(this.voando, 'drone já está no solo'); this.voando = false; this.mov('land'); }
}

/* Tello simulado no nível dos comandos de texto (usado no modo 2 e nos comandos colados) */
class TelloSimulado {
  constructor(S, bateria = 87) { this.S = S; this.bateria = bateria; this.conectado = false; this.voando = false; }
  enviar(cmd) {
    const [k] = cmd.split(' ');
    let r;
    if (k === 'command') { this.conectado = true; r = 'ok'; }
    else if (!this.conectado) r = 'error';
    else if (k === 'battery?') r = String(this.bateria);
    else if (k === 'takeoff') { if (this.voando) r = 'error'; else { this.voando = true; r = 'ok'; } }
    else if (k === 'land') { if (!this.voando) r = 'error'; else { this.voando = false; r = 'ok'; } }
    else if (k === 'stop') r = 'ok';
    else r = this.voando ? 'ok' : 'error';
    this.S.push({ t: 'mov', cmd, r });
    return r;
  }
}
class DroneTelloSimulado {
  constructor(S) { this.tr = new TelloSimulado(S); }
  exigirOk(c) { const r = this.tr.enviar(c); if (r.toLowerCase() !== 'ok') throw new FalhaDrone(c + ' respondeu: ' + r); }
  conectar() { this.exigirOk('command'); }
  consultarBateria() {
    const r = this.tr.enviar('battery?');
    const v = parseInt(r, 10);
    if (String(v) === r && v >= 0 && v <= 100) { this.tr.S.push({ t: 'bat', v }); return v; }
    throw new FalhaDrone('bateria inválida: ' + r);
  }
  decolar() { this.exigirOk('takeoff'); }
  avancar(cm) { this.exigirOk('forward ' + cm); }
  girarDireita(g) { this.exigirOk('cw ' + g); }
  pousar() { this.exigirOk('land'); }
}

/* ---------- fluxo do Main ---------- */
export function motorMain(tokens) {
  const S = [];
  const fila = [...tokens];
  const rel = (a, p, r) => S.push({ t: 'rel', l: [a, p, r.replaceAll(';', ',')] });
  const ler = p => {
    if (!fila.length) throw new Faltou(p);
    const v = fila.shift();
    S.push({ t: 'pergunta', texto: p, valor: v });
    return v;
  };
  const lerInt = p => {
    const t = ler(p);
    if (!/^[+-]?\d+$/.test(t)) throw new Invalido('Número inteiro inválido: ' + t);
    const n = parseInt(t, 10);
    if (n > 2147483647 || n < -2147483648) throw new Invalido('Número inteiro inválido: ' + t);
    return n;
  };
  let ok = null;
  try {
    const modo = lerInt('Modo (1 = simulado, 2 = Tello real): ');
    let maximo = 500, drone;
    if (modo === 1) {
      const bateria = lerInt('Bateria simulada (%): ');
      const falha = lerInt('Avanço sem resposta (0 = nenhum): ');
      drone = new DroneSimulado(S, bateria, falha);
    } else if (modo === 2) {
      maximo = lerInt('Lado máximo permitido pelo professor (cm): ');
      drone = new DroneTelloSimulado(S);
      S.push({ t: 'out', cls: 'dica', text: 'Neste site o modo 2 usa um Tello simulado, com 87% de bateria. O drone de verdade fica na Central de testes.' });
    } else throw new Invalido('Modo inválido');
    const comp = lerInt('Comprimento (cm): ');
    const larg = lerInt('Largura (cm): ');
    const missao = Missao.retangulo(comp, larg, maximo);
    S.push({ t: 'out', text: 'Sequência planejada:' });
    missao.acoes.forEach(a => S.push({ t: 'out', text: '  ' + a }));
    S.push({ t: 'plano', pts: planoDe(missao.comandos()) });
    const resp = ler('Confirmar decolagem? (s/n): ');
    if (resp.toLowerCase() === 's') {
      ok = missao.executar(drone, rel);
      S.push({ t: 'out', text: ok ? 'Missão concluída.' : 'Missão não concluída.' });
    } else rel('Missao', '-', 'CANCELADA pelo operador');
  } catch (e) {
    if (e instanceof Invalido) rel('Validacao', '-', 'RECUSADA: ' + e.message);
    else if (e instanceof Faltou) S.push({ t: 'out', cls: 'dica', text: `Faltou um valor: o programa perguntaria "${e.message.trim()}". Complete o teste ou use o formulário Montar teste.` });
    else throw e;
  }
  S.push({ t: 'fim', ok });
  return S;
}

/* ---------- comandos do kit do Tello colados ---------- */
export function validarSdk(c) {
  if (/^(command|takeoff|land|stop|battery\?)$/.test(c)) return null;
  let m = c.match(/^(forward|back|left|right|up|down) (\d+)$/);
  if (m) { const n = +m[2]; return n >= 20 && n <= 500 ? null : 'a distância vai de 20 a 500 cm'; }
  m = c.match(/^(cw|ccw) (\d+)$/);
  if (m) { const n = +m[2]; return n >= 1 && n <= 360 ? null : 'o giro vai de 1 a 360 graus'; }
  return 'comando não suportado nesta página';
}

export function motorSdk(linhas) {
  const S = [];
  const cmds = linhas.map(l => l.toLowerCase().replace(/\s+/g, ' ').trim());
  const erros = [];
  cmds.forEach((c, i) => { const e = validarSdk(c); if (e) erros.push(`linha ${i + 1}: ${c}  (${e})`); });
  if (erros.length) {
    erros.forEach(e => S.push({ t: 'out', cls: 'err', text: e }));
    S.push({ t: 'out', cls: 'dica', text: 'Nada foi enviado. Corrija as linhas acima.' });
    S.push({ t: 'fim', ok: null });
    return S;
  }
  if (cmds[0] !== 'command') {
    cmds.unshift('command');
    S.push({ t: 'out', cls: 'dica', text: 'Acrescentei "command" no começo, porque o Tello só aceita comandos depois dele.' });
  }
  S.push({ t: 'plano', pts: planoDe(cmds) });
  const tr = new TelloSimulado(S);
  let voando = false, falhou = false;
  for (const c of cmds) {
    S.push({ t: 'out', cls: 'in', text: '> ' + c });
    const r = tr.enviar(c);
    const bom = /^(ok|\d+)$/i.test(r);
    S.push({ t: 'out', cls: bom ? 'ok' : 'err', text: '< ' + r });
    if (!bom) { falhou = true; break; }
    if (c === 'takeoff') voando = true;
    if (c === 'land') voando = false;
  }
  if (falhou && voando) {
    S.push({ t: 'out', cls: 'dica', text: 'Tentando pousar por segurança...' });
    S.push({ t: 'out', cls: 'in', text: '> land' });
    const r = tr.enviar('land');
    S.push({ t: 'out', cls: /^ok$/i.test(r) ? 'ok' : 'err', text: '< ' + r });
    if (/^ok$/i.test(r)) voando = false;
  }
  if (voando) S.push({ t: 'out', cls: 'dica', text: 'O drone ainda está no ar. O Tello pousa sozinho depois de 15 segundos sem comandos.' });
  S.push({ t: 'fim', ok: !falhou });
  return S;
}

/* ---------- testes automáticos (versão da página) ---------- */
export function motorSuite() {
  const casos = [
    ['missão válida', ['1', '80', '0', '100', '60', 's'], l => l.some(x => x[0] === 'Pousar' && x[2] === 'OK') && !l.some(x => /ERRO|NAO CONFIRMADA|RECUSADA/.test(x[2]))],
    ['distância inválida', ['1', '80', '0', '100', '10'], l => l.some(x => x[2].includes('RECUSADA') && x[2].includes('largura')) && !l.some(x => x[0] === 'Decolar')],
    ['bateria 29%', ['1', '29', '0', '100', '60', 's'], l => l.some(x => x[2].startsWith('RECUSADA: bateria 29%')) && !l.some(x => x[0] === 'Decolar')],
    ['bateria 30%', ['1', '30', '0', '100', '60', 's'], l => l.some(x => x[0] === 'Pousar' && x[2] === 'OK')],
    ['falha no segundo avanço', ['1', '80', '2', '100', '60', 's'], l => l.some(x => x[2].startsWith('NAO CONFIRMADA')) && l.some(x => x[0] === 'PousoDeEmergencia' && x[2] === 'CONFIRMADO') && l.filter(x => x[0] === 'Avancar').length === 2]
  ];
  const S = [{ t: 'out', text: 'Rodando os cenários do enunciado na própria página:' }];
  let passou = 0;
  for (const [nome, valores, teste] of casos) {
    const linhas = motorMain(valores).filter(s => s.t === 'rel').map(s => s.l);
    const ok = teste(linhas);
    if (ok) passou++;
    S.push({ t: 'out', cls: ok ? 'ok' : 'err', text: (ok ? '>>> PASSOU: ' : '>>> FALHOU: ') + nome });
  }
  S.push({ t: 'out', text: `${passou} de ${casos.length} cenários passaram.` });
  S.push({ t: 'out', cls: 'dica', text: 'Os testes de comunicação por UDP com o Tello falso só rodam no Java: use o Teste 6 no PowerShell.' });
  S.push({ t: 'fim', ok: null });
  return S;
}

/* ---------- o que foi colado ---------- */
const SDK_INICIO = /^(command|takeoff|land|stop|battery\?|(?:forward|back|left|right|up|down|cw|ccw)\b.*)$/i;
export function interpretar(texto) {
  const t = texto.trim();
  if (!t) return { tipo: 'vazio' };
  const linhas = t.split(/\r?\n/).map(s => s.trim()).filter(s => s && !s.startsWith('#'));
  if (/\bjava\b.*\bTestes\b/i.test(t)) return { tipo: 'suite' };
  if (/^javac\b/im.test(t) && !/\bMain\b/.test(t)) return { tipo: 'compilar' };
  if (linhas.length && SDK_INICIO.test(linhas[0]) && !/^\d/.test(linhas[0])) return { tipo: 'sdk', linhas };
  let corpo;
  if (t.includes('|')) corpo = t.split('|')[0];
  else corpo = linhas.filter(l => !/^java\b/i.test(l)).join('\n');
  const tokens = [...corpo.matchAll(/"([^"]*)"|'([^']*)'|([^\s,"']+)/g)].map(m => m[1] ?? m[2] ?? m[3]).filter(s => s !== '');
  return { tipo: 'main', tokens, javaMain: /\bjava\b.*\bMain\b/.test(t) };
}

export function executarLocal(i) {
  if (i.tipo === 'main') return motorMain(i.tokens);
  if (i.tipo === 'sdk') return motorSdk(i.linhas);
  if (i.tipo === 'suite') return motorSuite();
  return [{ t: 'out', cls: 'dica', text: 'Este comando compila o programa Java e roda no PowerShell. Para ver o drone voar, cole um dos testes.' }, { t: 'fim', ok: null }];
}
