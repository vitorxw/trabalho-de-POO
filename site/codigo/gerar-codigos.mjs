/* Lê os arquivos .java do trabalho e gera os trechos de código mostrados no site (src/codigos.json). */
import fs from 'fs';
import path from 'path';

const SRC = process.argv[2] || '../../src';
const ler = f => fs.readFileSync(path.join(SRC, f), 'utf8').replace(/\r/g, '');

/* arquivo inteiro */
const inteiro = f => ({ arquivo: f, codigo: ler(f).trim() });

/* um método: da linha que contém a assinatura até a chave que fecha */
function metodo(f, assinatura) {
  const linhas = ler(f).split('\n');
  const i = linhas.findIndex(l => l.includes(assinatura));
  if (i < 0) throw new Error(`não achei "${assinatura}" em ${f}`);
  let ini = i;
  while (ini > 0 && /^\s*(\/\*\*|\*\s|\*\/|@\w+\s*$)/.test(linhas[ini - 1])) ini--;
  let nivel = 0, fim = i, abriu = false;
  for (let k = i; k < linhas.length; k++) {
    for (const c of linhas[k]) { if (c === '{') { nivel++; abriu = true; } else if (c === '}') nivel--; }
    if (abriu && nivel <= 0) { fim = k; break; }
  }
  return recuo(linhas.slice(ini, fim + 1));
}

/* um intervalo: da primeira linha com "de" até a primeira linha seguinte com "ate" */
function trecho(f, de, ate) {
  const linhas = ler(f).split('\n');
  const i = linhas.findIndex(l => l.includes(de));
  if (i < 0) throw new Error(`não achei "${de}" em ${f}`);
  const j = linhas.findIndex((l, k) => k >= i && l.includes(ate));
  if (j < 0) throw new Error(`não achei "${ate}" em ${f}`);
  return recuo(linhas.slice(i, j + 1));
}

function recuo(ls) {
  const min = Math.min(...ls.filter(l => l.trim()).map(l => l.match(/^\s*/)[0].length));
  return ls.map(l => l.slice(min)).join('\n');
}

const bloco = (f, ...partes) => ({ arquivo: f, codigo: partes.join('\n\n') });

const C = {
  conectar: [
    { arquivo: 'Drone.java', codigo: trecho('Drone.java', 'public interface Drone', 'void conectar()') + '\n    // ... demais operações\n}' },
    bloco('DroneTello.java', metodo('DroneTello.java', 'public void conectar()'), metodo('DroneTello.java', 'private void exigirOk'))
  ],
  bateria: [
    bloco('DroneTello.java', metodo('DroneTello.java', 'public int consultarBateria()')),
    bloco('DroneSimulado.java', metodo('DroneSimulado.java', 'public int consultarBateria()'))
  ],
  decolar: [
    inteiro('Decolar.java'),
    bloco('DroneTello.java', metodo('DroneTello.java', 'public void decolar()')),
    bloco('DroneSimulado.java', metodo('DroneSimulado.java', 'public void decolar()'))
  ],
  avancar: [
    inteiro('Avancar.java'),
    bloco('DroneTello.java', metodo('DroneTello.java', 'public void avancar(')),
    bloco('DroneSimulado.java', metodo('DroneSimulado.java', 'public void avancar('))
  ],
  girar: [
    inteiro('GirarDireita.java'),
    bloco('DroneTello.java', metodo('DroneTello.java', 'public void girarDireita(')),
    bloco('DroneSimulado.java', metodo('DroneSimulado.java', 'public void girarDireita('))
  ],
  pousar: [
    inteiro('Pousar.java'),
    bloco('DroneTello.java', metodo('DroneTello.java', 'public void pousar()')),
    bloco('DroneSimulado.java', metodo('DroneSimulado.java', 'public void pousar()'))
  ],
  udp: [
    bloco('DroneTello.java', metodo('DroneTello.java', 'private String enviar('), metodo('DroneTello.java', 'private void descartarAtrasadas('))
  ],
  inicio: [inteiro('Drone.java'), inteiro('AcaoDeVoo.java')],
  t1: [
    bloco('Missao.java', metodo('Missao.java', 'public static Missao retangulo('), metodo('Missao.java', 'public boolean executar(')),
    bloco('RelatorioMissao.java', metodo('RelatorioMissao.java', 'public void registrar('), metodo('RelatorioMissao.java', 'public void salvar('))
  ],
  t2: [
    bloco('Missao.java', metodo('Missao.java', 'private static void validar(')),
    bloco('Avancar.java', metodo('Avancar.java', 'public Avancar(int cm)'))
  ],
  t3: [
    bloco('Missao.java', trecho('Missao.java', 'BATERIA_MINIMA = 30', 'BATERIA_MINIMA = 30'), '...', trecho('Missao.java', 'int bateria = drone.consultarBateria();', 'return false;') + '\n}')
  ],
  t4: [
    bloco('DroneSimulado.java', trecho('DroneSimulado.java', 'private final int bateria;', 'private final int avancoSemResposta;'), metodo('DroneSimulado.java', 'public DroneSimulado(int bateria, int avancoSemResposta)'))
  ],
  t5: [
    bloco('DroneSimulado.java', metodo('DroneSimulado.java', 'public void avancar(')),
    bloco('Missao.java', trecho('Missao.java', 'for (AcaoDeVoo acao : acoes)', 'return true;'), metodo('Missao.java', 'private void pousoDeEmergencia(')),
    inteiro('FalhaComunicacaoException.java')
  ],
  t6: [
    bloco('Testes.java', metodo('Testes.java', 'static void verificar('), trecho('Testes.java', 'Missao m = Missao.retangulo(100, 60, 500);', '"falha no segundo avanço");'))
  ],
  t7: [
    bloco('Main.java', trecho('Main.java', 'int modo = ler(in,', 'else throw new IllegalArgumentException("Modo inválido");')),
    bloco('DroneTello.java', trecho('DroneTello.java', 'public DroneTello() {', 'public DroneTello() {'))
  ],
  t8: [
    bloco('Main.java', trecho('Main.java', 'maximo = ler(in,', 'maximo = ler(in,'), trecho('Main.java', 'Missao missao = Missao.retangulo(', 'Missao missao = Missao.retangulo(')),
    bloco('Missao.java', metodo('Missao.java', 'private static void validar('))
  ]
};

fs.writeFileSync(new URL('./src/codigos.json', import.meta.url), JSON.stringify(C, null, 1));
console.log('trechos gerados:', Object.keys(C).length);
