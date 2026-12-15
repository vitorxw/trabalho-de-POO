import * as THREE from 'three';
import { OrbitControls } from 'three/examples/jsm/controls/OrbitControls.js';
import { RoundedBoxGeometry } from 'three/examples/jsm/geometries/RoundedBoxGeometry.js';

const DIR = { forward: 0, back: 180, right: 90, left: -90 };
const rad = g => g * Math.PI / 180;
const esperar = ms => new Promise(r => setTimeout(r, ms));
const suave = p => p * p * (3 - 2 * p);
const fmt = n => Math.round(n).toLocaleString('pt-BR');

const COR = { teal: 0x0b8fb5, tealEsc: 0x096f8e, grafite: 0x22313f, branco: 0xf5f8fb, chao: 0xf4f9fc, ceu: 0xe6f1f8 };

/* texto em 3D (sprite com fundo arredondado); altura em unidades da cena */
function rotulo(texto, { cor = '#0a6f8f', fundo = 'rgba(255,255,255,0.94)', borda = '#b9d6e6', altura = 12, destaque = false } = {}) {
  const dpr = 2, fonte = destaque ? 56 : 50, pad = 34;
  const medida = document.createElement('canvas').getContext('2d');
  const fam = `${destaque ? 700 : 600} ${fonte}px system-ui, "Segoe UI", Roboto, sans-serif`;
  medida.font = fam;
  const w = Math.ceil(medida.measureText(texto).width) + pad * 2, h = fonte + 44;
  const c = document.createElement('canvas');
  c.width = w * dpr; c.height = h * dpr;
  const g = c.getContext('2d');
  g.scale(dpr, dpr);
  g.fillStyle = fundo; g.strokeStyle = borda; g.lineWidth = 4;
  g.beginPath(); g.roundRect(3, 3, w - 6, h - 6, (h - 6) / 2); g.fill(); g.stroke();
  g.fillStyle = cor; g.font = fam;
  g.textAlign = 'center'; g.textBaseline = 'middle';
  g.fillText(texto, w / 2, h / 2 + 2);
  const tex = new THREE.CanvasTexture(c);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.anisotropy = 4;
  const sp = new THREE.Sprite(new THREE.SpriteMaterial({ map: tex, transparent: true, depthWrite: false, depthTest: false }));
  sp.scale.set(altura * w / h, altura, 1);
  sp.renderOrder = 20;
  return sp;
}

/* modelo do drone, parecido com o Tello: corpo branco, anéis de proteção e hélices */
function criarDrone() {
  const g = new THREE.Group();
  const m = new THREE.Group();
  g.add(m);
  const branco = new THREE.MeshStandardMaterial({ color: COR.branco, roughness: 0.38, metalness: 0.05 });
  const grafite = new THREE.MeshStandardMaterial({ color: COR.grafite, roughness: 0.5, metalness: 0.25 });
  const teal = new THREE.MeshStandardMaterial({ color: COR.teal, roughness: 0.3, emissive: COR.teal, emissiveIntensity: 0.35 });
  const verde = new THREE.MeshStandardMaterial({ color: 0x43e0a6, emissive: 0x43e0a6, emissiveIntensity: 0.9 });
  const vermelho = new THREE.MeshStandardMaterial({ color: 0xff5a4d, emissive: 0xff5a4d, emissiveIntensity: 0.9 });

  const corpo = new THREE.Mesh(new RoundedBoxGeometry(9.5, 3.2, 6.6, 5, 1.3), branco);
  m.add(corpo);
  const faixa = new THREE.Mesh(new RoundedBoxGeometry(5.4, 0.6, 4.2, 3, 0.25), teal);
  faixa.position.y = 1.55; m.add(faixa);
  const bateria = new THREE.Mesh(new RoundedBoxGeometry(6.2, 1.4, 4.8, 3, 0.5), grafite);
  bateria.position.y = -2; m.add(bateria);
  const lente = new THREE.Mesh(new THREE.SphereGeometry(1.25, 20, 14), grafite);
  lente.position.set(4.4, -0.1, 0); lente.scale.set(0.8, 1, 1); m.add(lente);
  const ledF = new THREE.Mesh(new THREE.SphereGeometry(0.5, 12, 10), verde);
  ledF.position.set(4.6, 1.0, 1.8); m.add(ledF);
  const ledF2 = ledF.clone(); ledF2.position.z = -1.8; m.add(ledF2);
  const ledT = new THREE.Mesh(new THREE.SphereGeometry(0.5, 12, 10), vermelho);
  ledT.position.set(-4.6, 0.8, 0); m.add(ledT);

  const hel = [];
  const discos = [];
  const o = 6.6;
  [[1, 1], [1, -1], [-1, 1], [-1, -1]].forEach(([sx, sz], i) => {
    const braco = new THREE.Mesh(new RoundedBoxGeometry(9.2, 0.9, 1.1, 2, 0.3), branco);
    braco.position.set(sx * o / 2, 0.1, sz * o / 2);
    braco.rotation.y = -Math.atan2(sz, sx) + Math.PI;
    braco.rotation.y = Math.atan2(-sz * o, sx * o);
    m.add(braco);
    const anel = new THREE.Mesh(new THREE.TorusGeometry(4.1, 0.42, 10, 44), branco);
    anel.rotation.x = Math.PI / 2; anel.position.set(sx * o, 0.3, sz * o);
    m.add(anel);
    const grupo = new THREE.Group();
    grupo.position.set(sx * o, 1.2, sz * o);
    const cubo = new THREE.Mesh(new THREE.CylinderGeometry(0.55, 0.55, 0.7, 14), grafite);
    grupo.add(cubo);
    const lamina = new THREE.Mesh(new THREE.BoxGeometry(7, 0.14, 0.95), grafite);
    lamina.position.y = 0.3; grupo.add(lamina);
    m.add(grupo);
    hel.push({ g: grupo, dir: i % 2 ? 1 : -1 });
    const disco = new THREE.Mesh(new THREE.CircleGeometry(3.7, 36), new THREE.MeshBasicMaterial({ color: COR.teal, transparent: true, opacity: 0.0, side: THREE.DoubleSide, depthWrite: false }));
    disco.rotation.x = -Math.PI / 2; disco.position.set(sx * o, 1.6, sz * o);
    m.add(disco);
    discos.push(disco);
  });
  m.traverse(o2 => { if (o2.isMesh && !discos.includes(o2)) { o2.castShadow = true; } });
  return { g, m, hel, discos };
}

/* verdadeiro se nenhum lado do polígono cruza outro */
function poligonoSimples(p) {
  const n = p.length;
  const cruza = (a, b, c, d) => {
    const o = (p1, p2, p3) => Math.sign((p2.x - p1.x) * (p3.y - p1.y) - (p2.y - p1.y) * (p3.x - p1.x));
    return o(a, b, c) * o(a, b, d) < 0 && o(c, d, a) * o(c, d, b) < 0;
  };
  for (let i = 0; i < n; i++) {
    for (let j = i + 2; j < n; j++) {
      if (i === 0 && j === n - 1) continue;
      if (cruza(p[i], p[(i + 1) % n], p[j], p[(j + 1) % n])) return false;
    }
  }
  return true;
}

export class Cena {
  constructor(canvas, aoQuadro) {
    this.canvas = canvas;
    this.aoQuadro = aoQuadro || (() => {});
    this.renderer = new THREE.WebGLRenderer({ canvas, antialias: true });
    this.renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
    this.renderer.shadowMap.enabled = true;
    this.renderer.shadowMap.type = THREE.PCFSoftShadowMap;
    this.renderer.toneMapping = THREE.NoToneMapping;
    this.renderer.outputColorSpace = THREE.SRGBColorSpace;

    this.scene = new THREE.Scene();
    this.scene.background = new THREE.Color(COR.ceu);
    this.scene.fog = new THREE.Fog(COR.ceu, 900, 3200);
    this.camera = new THREE.PerspectiveCamera(40, 1, 1, 8000);
    this.controls = new OrbitControls(this.camera, canvas);
    this.controls.enableDamping = true;
    this.controls.dampingFactor = 0.08;
    this.controls.maxPolarAngle = Math.PI * 0.49;
    this.controls.minDistance = 30;
    this.controls.maxDistance = 4000;

    this.scene.add(new THREE.HemisphereLight(0xffffff, 0xcfe0ec, 1.7));
    this.sol = new THREE.DirectionalLight(0xffffff, 1.5);
    this.sol.castShadow = true;
    this.sol.shadow.mapSize.set(2048, 2048);
    this.sol.shadow.bias = -0.0004;
    this.sol.shadow.normalBias = 0.4;
    this.scene.add(this.sol, this.sol.target);

    const chao = new THREE.Mesh(new THREE.CircleGeometry(6000, 64), new THREE.MeshStandardMaterial({ color: 0xffffff, roughness: 1 }));
    chao.rotation.x = -Math.PI / 2; chao.receiveShadow = true;
    this.scene.add(chao);

    this.drone = criarDrone();
    this.scene.add(this.drone.g);
    this.prumo = new THREE.Line(new THREE.BufferGeometry().setFromPoints([new THREE.Vector3(), new THREE.Vector3(0, 1, 0)]), new THREE.LineBasicMaterial({ color: COR.teal, transparent: true, opacity: 0.55 }));
    this.scene.add(this.prumo);
    this.alvoChao = new THREE.Mesh(new THREE.RingGeometry(0.8, 1, 40), new THREE.MeshBasicMaterial({ color: COR.teal, transparent: true, opacity: 0.55, side: THREE.DoubleSide }));
    this.alvoChao.rotation.x = -Math.PI / 2;
    this.scene.add(this.alvoChao);

    this.raiz = new THREE.Group();
    this.scene.add(this.raiz);

    this.modoCamera = 'orbita';
    this.tweenCam = null;
    this.spin = 0;
    this.cancelar = false;
    this.bateria = null;
    this.relogio = new THREE.Clock();

    new ResizeObserver(() => this.ajustar()).observe(canvas.parentElement);
    this.ajustar();
    this.preparar([[0, 0], [100, 0], [100, 60], [0, 60], [0, 0]]);
    this.laco();
  }

  ajustar() {
    const p = this.canvas.parentElement;
    const w = Math.max(10, p.clientWidth), h = Math.max(10, p.clientHeight);
    this.renderer.setSize(w, h, false);
    this.camera.aspect = w / h;
    this.camera.updateProjectionMatrix();
  }

  limpar() {
    while (this.raiz.children.length) {
      const o = this.raiz.children.pop();
      o.traverse(x => {
        if (x.geometry) x.geometry.dispose();
        if (x.material) { (Array.isArray(x.material) ? x.material : [x.material]).forEach(mm => { if (mm.map) mm.map.dispose(); mm.dispose(); }); }
      });
    }
  }

  /* monta o cenário para uma rota prevista (pontos no chão, em centímetros) */
  preparar(pts) {
    this.limpar();
    this.cancelar = false;
    this.est = { x: 0, y: 0, h: 0, alt: 0, voando: false, dist: 0, estado: 'No solo', pitch: 0, roll: 0 };
    this.trail = [[0, 0]];
    this.trail3 = [[0, 0, 0]];
    this.falhou = false;
    this.rotuloArea = null;
    this.marca = null;

    const xs = pts.map(p => p[0]).concat(0), ys = pts.map(p => p[1]).concat(0);
    const minX = Math.min(...xs), maxX = Math.max(...xs), minY = Math.min(...ys), maxY = Math.max(...ys);
    const sx = maxX - minX, sy = maxY - minY;
    const span = Math.max(sx, sy, 60);
    const u = Math.max(0.9, span / 110);
    this.u = u;
    this.centro = new THREE.Vector3((minX + maxX) / 2, 0, (minY + maxY) / 2);
    this.span = span;

    /* grade */
    const passo = [10, 20, 25, 50, 100, 200, 250, 500].find(s => s >= span / 9) || 500;
    const tam = Math.ceil((span * 2.1) / passo / 2) * passo * 2;
    const cx = Math.round(this.centro.x / passo) * passo, cz = Math.round(this.centro.z / passo) * passo;
    const grade = new THREE.GridHelper(tam, tam / passo, 0x9cbfd4, 0xd5e5ef);
    grade.position.set(cx, 0.05, cz);
    grade.material.transparent = true; grade.material.opacity = 0.9;
    this.raiz.add(grade);
    const grade2 = new THREE.GridHelper(tam, tam / (passo * 5) >= 1 ? tam / (passo * 5) : 1, 0x6fa1bd, 0x6fa1bd);
    grade2.position.set(cx, 0.06, cz);
    grade2.material.transparent = true; grade2.material.opacity = 0.35;
    this.raiz.add(grade2);

    /* escala nos eixos */
    const eixoMax = Math.ceil((span * 1.1) / passo) * passo;
    for (let x = Math.ceil((minX - span * 0.3) / passo) * passo; x <= maxX + span * 0.3; x += passo * (span > 250 ? 2 : 1)) {
      if (x === 0) continue;
      const s = rotulo(String(x), { altura: 5 * u, cor: '#7b92a6', fundo: 'rgba(255,255,255,0.0)', borda: 'rgba(255,255,255,0)' });
      s.position.set(x, 0.6, minY - span * 0.1 - 6 * u);
      this.raiz.add(s);
    }
    void eixoMax;

    /* base */
    const base = new THREE.Mesh(new THREE.RingGeometry(5 * u, 7.5 * u, 56), new THREE.MeshBasicMaterial({ color: COR.teal, side: THREE.DoubleSide }));
    base.rotation.x = -Math.PI / 2; base.position.y = 0.12;
    const baseMiolo = new THREE.Mesh(new THREE.CircleGeometry(5 * u, 48), new THREE.MeshBasicMaterial({ color: 0xdff2f9, side: THREE.DoubleSide }));
    baseMiolo.rotation.x = -Math.PI / 2; baseMiolo.position.y = 0.1;
    this.raiz.add(base, baseMiolo);
    const rb = rotulo('BASE', { altura: 8 * u, destaque: true });
    rb.position.set(-18 * u, 5 * u, -14 * u);
    this.raiz.add(rb);

    /* rota prevista em tracejado */
    const dash = 7 * u, gap = 6 * u, larg = 1.3 * u;
    const mats = [];
    for (let i = 1; i < pts.length; i++) {
      const a = pts[i - 1], b = pts[i];
      const dx = b[0] - a[0], dz = b[1] - a[1], len = Math.hypot(dx, dz);
      if (len < 1) continue;
      const n = Math.max(1, Math.floor(len / (dash + gap)));
      const ang = -Math.atan2(dz, dx);
      for (let k = 0; k < n; k++) {
        const t = (k * (dash + gap) + dash / 2) / len;
        mats.push([a[0] + dx * t, a[1] + dz * t, ang, dash]);
      }
    }
    if (mats.length) {
      const inst = new THREE.InstancedMesh(new THREE.BoxGeometry(1, 0.3, 1), new THREE.MeshBasicMaterial({ color: 0x5f9fba }), mats.length);
      const mtx = new THREE.Matrix4(), q = new THREE.Quaternion(), sc = new THREE.Vector3(), ps = new THREE.Vector3();
      mats.forEach(([x, z, ang, d], i) => {
        q.setFromAxisAngle(new THREE.Vector3(0, 1, 0), ang);
        sc.set(d, 1, larg); ps.set(x, 0.18, z);
        mtx.compose(ps, q, sc);
        inst.setMatrixAt(i, mtx);
      });
      this.raiz.add(inst);
    }

    /* postes nos cantos e medidas de cada lado */
    const vistos = [];
    for (let i = 0; i < pts.length; i++) {
      const p = pts[i];
      if (i > 0 && vistos.some(v => Math.hypot(v[0] - p[0], v[1] - p[1]) < 2)) continue;
      vistos.push(p);
      if (i === 0) continue;
      const poste = new THREE.Mesh(new THREE.CylinderGeometry(0.7 * u, 0.7 * u, 13 * u, 12), new THREE.MeshStandardMaterial({ color: 0xffffff, roughness: 0.5 }));
      poste.position.set(p[0], 6.5 * u, p[1]); poste.castShadow = true;
      const topo = new THREE.Mesh(new THREE.SphereGeometry(2 * u, 16, 12), new THREE.MeshStandardMaterial({ color: COR.teal, emissive: COR.teal, emissiveIntensity: 0.4 }));
      topo.position.set(p[0], 13.5 * u, p[1]); topo.castShadow = true;
      this.raiz.add(poste, topo);
    }
    for (let i = 1; i < pts.length; i++) {
      const a = pts[i - 1], b = pts[i];
      const dx = b[0] - a[0], dz = b[1] - a[1], len = Math.hypot(dx, dz);
      if (len < 1) continue;
      let nx = -dz / len, nz = dx / len;
      const mx = (a[0] + b[0]) / 2, mz = (a[1] + b[1]) / 2;
      if ((mx - this.centro.x) * nx + (mz - this.centro.z) * nz < 0) { nx = -nx; nz = -nz; }
      const s = rotulo(fmt(len) + ' cm', { altura: 7.5 * u, cor: '#2f566f', borda: '#9cc3d8' });
      s.position.set(mx + nx * 13 * u, 1.5 * u, mz + nz * 13 * u);
      this.raiz.add(s);
    }

    /* trilha, ar e área */
    this.fitas = new THREE.Group(); this.raiz.add(this.fitas);
    this.matFita = new THREE.MeshStandardMaterial({ color: COR.teal, emissive: COR.teal, emissiveIntensity: 0.55, roughness: 0.4 });
    this.fitaViva = new THREE.Mesh(new THREE.BoxGeometry(1, 1, 1), this.matFita);
    this.fitaViva.visible = false; this.raiz.add(this.fitaViva);
    this.larguraFita = 2 * u;
    this.matArea = new THREE.MeshBasicMaterial({ color: 0x1fb6a0, transparent: true, opacity: 0.26, side: THREE.DoubleSide, depthWrite: false });
    this.malhaArea = new THREE.Mesh(new THREE.BufferGeometry(), this.matArea);
    this.malhaArea.position.y = 0.08; this.malhaArea.renderOrder = 2;
    this.contorno = new THREE.LineLoop(new THREE.BufferGeometry(), new THREE.LineBasicMaterial({ color: 0x0b8fb5 }));
    this.contorno.position.y = 0.2;
    this.raiz.add(this.malhaArea, this.contorno);
    this.ar = new THREE.Line(new THREE.BufferGeometry(), new THREE.LineBasicMaterial({ color: 0x0b8fb5, transparent: true, opacity: 0.3 }));
    this.raiz.add(this.ar);
    this.ar.visible = this.modoCamera !== 'topo';
    this.area = 0;
    this.ultAreaN = -1;

    /* luz e sombra cobrem a área */
    const R = span * 1.4;
    const sc = this.sol.shadow.camera;
    sc.left = -R; sc.right = R; sc.top = R; sc.bottom = -R; sc.near = 10; sc.far = R * 6; sc.updateProjectionMatrix();
    this.sol.position.set(this.centro.x - R * 0.12, R * 2.6, this.centro.z + R * 0.2);
    this.sol.target.position.copy(this.centro);
    this.drone.g.scale.setScalar(1.25 * u);
    this.alvoChao.scale.setScalar(5.5 * u);

    this.aplicar();
    this.enquadrar(true);
  }

  distParaCaber(R, folga = 1.05) {
    const fov = rad(this.camera.fov / 2);
    return Math.max(R / Math.tan(fov), R / (Math.tan(fov) * this.camera.aspect)) * folga;
  }
  enquadrar(imediato = false) {
    const R = Math.hypot(this.span * 0.5 + 10 * this.u, 75 * Math.max(1, this.u * 0.8));
    const dist = this.distParaCaber(R * 0.95);
    const alvo = this.centro.clone(); alvo.y = 38 * Math.max(1, this.u * 0.8);
    const pos = new THREE.Vector3(alvo.x - dist * 0.22, alvo.y + dist * 0.6, alvo.z + dist * 0.78);
    this.irPara(pos, alvo, imediato ? 0 : 900);
  }
  vistaTopo() {
    const dist = this.distParaCaber(this.span * 0.58 + 16 * this.u, 1.1);
    this.irPara(new THREE.Vector3(this.centro.x, dist, this.centro.z + 0.01), this.centro.clone(), 900);
  }
  vistaLado() {
    const dist = this.distParaCaber(this.span * 0.6 + 16 * this.u, 1.15);
    const alvo = this.centro.clone(); alvo.y = 25;
    this.irPara(new THREE.Vector3(this.centro.x, 25 + dist * 0.12, this.centro.z + dist), alvo, 900);
  }
  irPara(pos, alvo, ms) {
    if (!ms) { this.camera.position.copy(pos); this.controls.target.copy(alvo); this.controls.update(); this.tweenCam = null; return; }
    this.tweenCam = { p0: this.camera.position.clone(), t0: this.controls.target.clone(), p1: pos, t1: alvo, ini: performance.now(), ms };
  }
  definirModo(m) {
    this.modoCamera = m;
    if (this.ar) this.ar.visible = m !== 'topo';
    if (m === 'topo') this.vistaTopo();
    else if (m === 'lado') this.vistaLado();
    else if (m === 'orbita') this.enquadrar();
  }

  /* ---------- movimento ---------- */
  alvoDe(cmd, e) {
    const [k, v] = cmd.split(' ');
    const n = +v || 0;
    const a = { ...e };
    if (k in DIR) { const d = e.h + DIR[k]; a.x = e.x + n * Math.cos(rad(d)); a.y = e.y + n * Math.sin(rad(d)); a.dist = e.dist + n; }
    else if (k === 'cw') a.h = e.h + n;
    else if (k === 'ccw') a.h = e.h - n;
    else if (k === 'takeoff') a.alt = 80;
    else if (k === 'land') a.alt = 0;
    else if (k === 'up') a.alt = e.alt + n;
    else if (k === 'down') a.alt = Math.max(0, e.alt - n);
    return a;
  }
  duracaoMs(cmd) {
    const [k, v] = cmd.split(' ');
    const n = +v || 0;
    return { takeoff: 2000, land: 2000, forward: 600 + n * 14, back: 600 + n * 14, left: 600 + n * 14, right: 600 + n * 14, up: 500 + n * 12, down: 500 + n * 12, cw: 500 + n * 8, ccw: 500 + n * 8 }[k] ?? 0;
  }

  tween(D, fn) {
    return new Promise(res => {
      if (D <= 0) { fn(1); res(); return; }
      const t0 = performance.now();
      const passo = now => {
        if (this.cancelar) { res(); return; }
        const p = Math.min(1, (now - t0) / D);
        fn(p);
        if (p >= 1) res(); else requestAnimationFrame(passo);
      };
      requestAnimationFrame(passo);
    });
  }

  /* executa um comando visualmente. r = resposta do drone (null = sem resposta) */
  async mover(cmd, r, espera, fator) {
    const k = cmd.split(' ')[0];
    const e = this.est;
    if (r === null) {
      e.estado = 'Aguardando resposta';
      await esperar((espera || 1400) / (fator || 1));
      if (!this.cancelar) this.marcarFalha();
      return;
    }
    const move = ['takeoff', 'land', 'forward', 'back', 'left', 'right', 'up', 'down', 'cw', 'ccw'].includes(k);
    if (!move || String(r).toLowerCase() !== 'ok') { await esperar(fator ? 60 / fator : 0); return; }
    const ini = { ...e };
    const alvo = this.alvoDe(cmd, ini);
    const D = fator ? this.duracaoMs(cmd) / fator : 0;
    e.estado = k === 'takeoff' ? 'Decolando' : k === 'land' ? 'Pousando' : (k === 'cw' || k === 'ccw') ? 'Girando' : 'Voando';
    if (k === 'takeoff') e.voando = true;
    const translada = k in DIR;
    const tiltP = k === 'forward' ? 1 : k === 'back' ? -1 : 0;
    const tiltR = k === 'right' ? 1 : k === 'left' ? -1 : 0;
    const giro = k === 'cw' ? 1 : k === 'ccw' ? -1 : 0;
    await this.tween(D, p => {
      const s = suave(p);
      for (const c of ['x', 'y', 'h', 'alt', 'dist']) e[c] = ini[c] + (alvo[c] - ini[c]) * s;
      const pulso = Math.sin(Math.PI * p);
      e.pitch = 0.24 * tiltP * pulso;
      e.roll = 0.22 * tiltR * pulso + 0.16 * giro * pulso;
      this.aplicar();
    });
    if (this.cancelar) return;
    for (const c of ['x', 'y', 'h', 'alt', 'dist']) e[c] = alvo[c];
    e.pitch = 0; e.roll = 0;
    if (translada) { this.trail.push([e.x, e.y]); this.trail3.push([e.x, e.alt, e.y]); this.fecharFita(); }
    if (k === 'takeoff' || k === 'up' || k === 'down') this.trail3.push([e.x, e.alt, e.y]);
    if (k === 'land') { e.voando = false; this.trail3.push([e.x, 0, e.y]); }
    e.estado = e.voando ? 'Voando' : 'No solo';
    this.aplicar();
  }

  fecharFita() {
    const n = this.trail.length;
    if (n < 2) return;
    const a = this.trail[n - 2], b = this.trail[n - 1];
    this.fitas.add(this.criarFita(a, b));
    const j = new THREE.Mesh(new THREE.CylinderGeometry(this.larguraFita / 2, this.larguraFita / 2, 0.9, 16), this.matFita);
    j.position.set(b[0], 0.45, b[1]);
    this.fitas.add(j);
  }
  criarFita(a, b) {
    const m = new THREE.Mesh(new THREE.BoxGeometry(1, 0.9, 1), this.matFita);
    this.posFita(m, a, b);
    return m;
  }
  posFita(m, a, b) {
    const dx = b[0] - a[0], dz = b[1] - a[1], len = Math.hypot(dx, dz);
    m.position.set((a[0] + b[0]) / 2, 0.45, (a[1] + b[1]) / 2);
    m.rotation.y = -Math.atan2(dz, dx);
    m.scale.set(Math.max(len, 0.001), 1, this.larguraFita);
  }

  marcarFalha() {
    const e = this.est;
    this.falhou = true;
    e.estado = 'Sem resposta';
    if (!this.marca) {
      const g = new THREE.Group();
      const haste = new THREE.Mesh(new THREE.CylinderGeometry(0.6 * this.u, 0.6 * this.u, 16 * this.u, 10), new THREE.MeshStandardMaterial({ color: 0xc0322b }));
      haste.position.y = 8 * this.u; g.add(haste);
      const esf = new THREE.Mesh(new THREE.SphereGeometry(3.2 * this.u, 20, 14), new THREE.MeshStandardMaterial({ color: 0xc0322b, emissive: 0xc0322b, emissiveIntensity: 0.6 }));
      esf.position.y = 16 * this.u; g.add(esf);
      const q = rotulo('sem resposta', { altura: 8 * this.u, cor: '#c0322b', borda: '#f0b6b1' });
      q.position.y = 25 * this.u; g.add(q);
      this.marca = g;
    }
    this.marca.position.set(e.x, 0, e.y);
    this.raiz.add(this.marca);
  }

  /* ---------- fim da missão ---------- */
  fim(ok) {
    const e = this.est;
    if (ok === true) e.estado = 'Missão concluída';
    else if (ok === false) e.estado = e.voando ? 'Interrompida' : 'Missão não concluída';
    const t = this.trail, ini = t[0], fimP = t[t.length - 1];
    const fechou = t.length >= 4 && Math.hypot(ini[0] - fimP[0], ini[1] - fimP[1]) < 2;
    if (fechou && this.area > 0 && !this.falhou) this.mostrarArea();
  }
  mostrarArea() {
    if (this.rotuloArea) return;
    const xs = this.trail.map(p => p[0]), zs = this.trail.map(p => p[1]);
    const cx = (Math.min(...xs) + Math.max(...xs)) / 2, cz = (Math.min(...zs) + Math.max(...zs)) / 2;
    const s = rotulo('Área percorrida: ' + fmt(this.area) + ' cm²', { altura: 10 * this.u, destaque: true, cor: '#086a56', fundo: 'rgba(230,250,244,0.96)', borda: '#7fd3bd' });
    s.position.set(cx, 3 * this.u, cz);
    this.raiz.add(s);
    this.rotuloArea = s;
  }

  /* ---------- desenho por quadro ---------- */
  aplicar() {
    const e = this.est;
    const g = this.drone.g;
    g.position.set(e.x, e.alt + 3.6 * this.u, e.y);
    g.rotation.order = 'YZX';
    g.rotation.y = -rad(e.h);
    g.rotation.z = -e.pitch;
    g.rotation.x = e.roll;
    const pr = this.prumo.geometry.attributes.position;
    pr.setXYZ(0, e.x, 0.3, e.y); pr.setXYZ(1, e.x, e.alt + 2, e.y); pr.needsUpdate = true;
    this.alvoChao.position.set(e.x, 0.22, e.y);
    this.alvoChao.material.opacity = Math.min(0.55, 0.12 + e.alt / 160);
    this.prumo.visible = e.alt > 1;

    /* fita viva do último ponto até o drone */
    const ult = this.trail[this.trail.length - 1];
    if (e.voando && Math.hypot(e.x - ult[0], e.y - ult[1]) > 0.5) {
      this.fitaViva.visible = true;
      this.posFita(this.fitaViva, ult, [e.x, e.y]);
    } else this.fitaViva.visible = false;

    /* caminho no ar */
    const pts3 = this.trail3.map(p => new THREE.Vector3(p[0], p[1] + 3.6 * this.u, p[2]));
    if (e.voando) pts3.push(new THREE.Vector3(e.x, e.alt + 3.6 * this.u, e.y));
    this.ar.geometry.setFromPoints(pts3);

    /* área */
    const poly = this.trail.map(p => new THREE.Vector2(p[0], p[1]));
    if (e.voando && this.fitaViva.visible) poly.push(new THREE.Vector2(e.x, e.y));
    this.atualizarArea(poly);
  }

  atualizarArea(poly) {
    /* tira pontos repetidos em sequência e o ponto final igual ao inicial */
    const p = [];
    for (const q of poly) { const u = p[p.length - 1]; if (!u || Math.hypot(u.x - q.x, u.y - q.y) > 0.5) p.push(q); }
    if (p.length > 2 && Math.hypot(p[0].x - p[p.length - 1].x, p[0].y - p[p.length - 1].y) < 0.5) p.pop();
    const n = p.length;
    let a = 0;
    for (let i = 0; i < n; i++) { const q = p[i], r = p[(i + 1) % n]; a += q.x * r.y - r.x * q.y; }
    const simples = n >= 3 && poligonoSimples(p);
    this.area = simples ? Math.abs(a) / 2 : 0;
    if (!simples || this.area < 1) { this.malhaArea.visible = false; this.contorno.visible = false; this.ultChave = null; return; }
    const chave = n + ':' + p[n - 1].x.toFixed(1) + ':' + p[n - 1].y.toFixed(1);
    if (chave === this.ultChave) return;
    this.ultChave = chave;
    const tri = THREE.ShapeUtils.triangulateShape(p, []);
    const pos = new Float32Array(n * 3);
    p.forEach((q, i) => { pos[i * 3] = q.x; pos[i * 3 + 1] = 0; pos[i * 3 + 2] = q.y; });
    const geo = new THREE.BufferGeometry();
    geo.setAttribute('position', new THREE.BufferAttribute(pos, 3));
    geo.setIndex(tri.flat());
    this.malhaArea.geometry.dispose();
    this.malhaArea.geometry = geo;
    this.malhaArea.visible = true;
    this.contorno.geometry.dispose();
    this.contorno.geometry = new THREE.BufferGeometry().setFromPoints(p.map(q => new THREE.Vector3(q.x, 0, q.y)));
    this.contorno.visible = true;
  }

  laco() {
    const dt = Math.min(0.05, this.relogio.getDelta());
    const e = this.est;
    const voa = e.alt > 2;
    this.spin += ((voa ? 55 : 0) - this.spin) * Math.min(1, dt * 6);
    this.drone.hel.forEach(h => { h.g.rotation.y += h.dir * this.spin * dt; });
    this.drone.discos.forEach(d => { d.material.opacity = Math.min(0.2, this.spin / 55 * 0.2); });
    if (voa) this.drone.m.position.y = Math.sin(performance.now() / 260) * 0.35;
    else this.drone.m.position.y = 0;

    if (this.tweenCam) {
      const t = this.tweenCam, p = Math.min(1, (performance.now() - t.ini) / t.ms), s = suave(p);
      this.camera.position.lerpVectors(t.p0, t.p1, s);
      this.controls.target.lerpVectors(t.t0, t.t1, s);
      if (p >= 1) this.tweenCam = null;
    } else if (this.modoCamera === 'seguir') {
      const alvo = new THREE.Vector3(e.x, e.alt * 0.5, e.y);
      const delta = alvo.clone().sub(this.controls.target).multiplyScalar(Math.min(1, dt * 4));
      this.controls.target.add(delta);
      this.camera.position.add(delta);
    }
    this.controls.update();
    this.renderer.render(this.scene, this.camera);
    this.aoQuadro({ dist: e.dist, area: this.area, alt: e.alt, h: e.h, x: e.x, y: e.y, estado: e.estado, voando: e.voando, bateria: this.bateria });
    requestAnimationFrame(() => this.laco());
  }
}
