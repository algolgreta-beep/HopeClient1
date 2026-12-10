import * as THREE from "three";
import { RoomEnvironment } from "three/addons/environments/RoomEnvironment.js";

/* 3D-логотип: хромовые листья в луче света. Контуры совпадают с assets/logo.svg. */

const reduced = matchMedia("(prefers-reduced-motion: reduce)").matches;

function leaf(path) {
  const s = new THREE.Shape();
  path(s);
  return s;
}

function logoShapes() {
  return [
    leaf((s) => { s.moveTo(48, 42); s.quadraticCurveTo(36, 72, 4, 66); s.quadraticCurveTo(18, 44, 48, 42); }),
    leaf((s) => { s.moveTo(60, 40); s.quadraticCurveTo(90, 60, 86, 96); s.quadraticCurveTo(60, 74, 60, 40); }),
    leaf((s) => { s.moveTo(30, 54); s.lineTo(92, 24); s.lineTo(89, 19); s.lineTo(27, 49); s.lineTo(30, 54); }),
    leaf((s) => { s.moveTo(54, 38); s.quadraticCurveTo(42, 30, 37, 10); s.quadraticCurveTo(52, 22, 58, 36); s.lineTo(54, 38); }),
  ];
}

/* Разводы «жидкого металла» на хроме — как на исходном рендере. */
function liquidTexture() {
  const c = document.createElement("canvas");
  c.width = c.height = 512;
  const g = c.getContext("2d");
  g.fillStyle = "#808080";
  g.fillRect(0, 0, 512, 512);
  for (let i = 0; i < 70; i++) {
    g.strokeStyle = `rgba(${Math.random() < 0.5 ? "255,255,255" : "0,0,0"},${0.05 + Math.random() * 0.12})`;
    g.lineWidth = 2 + Math.random() * 14;
    g.beginPath();
    let x = Math.random() * 512, y = Math.random() * 512;
    g.moveTo(x, y);
    for (let k = 0; k < 4; k++) {
      g.bezierCurveTo(x + rand(120), y + rand(120), x + rand(160), y + rand(160), (x += rand(180)), (y += rand(180)));
    }
    g.stroke();
  }
  const t = new THREE.CanvasTexture(c);
  t.wrapS = t.wrapT = THREE.RepeatWrapping;
  t.repeat.set(0.02, 0.02);
  return t;
}
function mergeGeos(list) {
  // простое слияние non-indexed геометрий (позиции, нормали, uv)
  const flat = list.map((g) => (g.index ? g.toNonIndexed() : g));
  const out = new THREE.BufferGeometry();
  for (const name of ["position", "normal", "uv"]) {
    const arrays = flat.map((g) => g.getAttribute(name).array);
    const total = arrays.reduce((n, a) => n + a.length, 0);
    const merged = new Float32Array(total);
    let o = 0;
    for (const a of arrays) { merged.set(a, o); o += a.length; }
    out.setAttribute(name, new THREE.BufferAttribute(merged, flat[0].getAttribute(name).itemSize));
  }
  return out;
}
const rand = (n) => (Math.random() - 0.5) * n;

/* Объёмный луч: конус с аддитивным градиентом и мягкими краями. */
function beam(radiusTop, radiusBottom, length, strength) {
  const geo = new THREE.CylinderGeometry(radiusTop, radiusBottom, length, 48, 1, true);
  geo.translate(0, -length / 2, 0);
  const mat = new THREE.ShaderMaterial({
    transparent: true,
    depthWrite: false,
    side: THREE.DoubleSide,
    blending: THREE.AdditiveBlending,
    uniforms: { uTime: { value: 0 }, uStrength: { value: strength }, uLen: { value: length } },
    vertexShader: `
      varying float vY; varying vec3 vN; varying vec3 vView; varying vec2 vUv;
      uniform float uLen;
      void main() {
        vY = -position.y / uLen; vUv = uv;
        vec4 mv = modelViewMatrix * vec4(position, 1.0);
        vN = normalize(normalMatrix * normal); vView = normalize(-mv.xyz);
        gl_Position = projectionMatrix * mv;
      }`,
    fragmentShader: `
      varying float vY; varying vec3 vN; varying vec3 vView; varying vec2 vUv;
      uniform float uTime; uniform float uStrength;
      float hash(float n) { return fract(sin(n) * 43758.5453); }
      void main() {
        float edge = pow(abs(dot(vN, vView)), 2.2);
        float fall = smoothstep(0.0, 0.08, vY) * pow(1.0 - vY, 1.6);
        float streak = 0.55 + 0.45 * sin(vUv.x * 62.0 + uTime * 0.35) * sin(vUv.x * 23.0 - uTime * 0.21);
        float a = (0.25 + edge) * fall * streak * uStrength * 2.2;
        gl_FragColor = vec4(vec3(1.0, 0.99, 0.97) * a, a);
      }`,
  });
  return new THREE.Mesh(geo, mat);
}

export function initScene(canvas) {
  let renderer;
  try {
    renderer = new THREE.WebGLRenderer({ canvas, antialias: true, alpha: true, powerPreference: "high-performance" });
  } catch {
    return null;
  }
  renderer.setPixelRatio(Math.min(devicePixelRatio, 2));
  renderer.toneMapping = THREE.ACESFilmicToneMapping;
  renderer.toneMappingExposure = 1.15;
  renderer.outputColorSpace = THREE.SRGBColorSpace;

  const scene = new THREE.Scene();
  const camera = new THREE.PerspectiveCamera(35, 1, 0.1, 200);
  camera.position.set(0, 0, 14);

  const pmrem = new THREE.PMREMGenerator(renderer);
  scene.environment = pmrem.fromScene(new RoomEnvironment(), 0.04).texture;

  // ---------- логотип ----------
  // Каждая часть — отдельная геометрия со своим сдвигом по глубине:
  // так пересечения стебля и листьев не мерцают (z-fighting).
  const parts = logoShapes();
  const depthOffset = [0, 0, 2.2, -2.2];
  const geos = parts.map((shape, i) => {
    const g = new THREE.ExtrudeGeometry(shape, {
      depth: i >= 2 ? 4.5 : 6, bevelEnabled: true, bevelThickness: 1.4, bevelSize: i >= 2 ? 0.7 : 1.0,
      bevelSegments: 8, curveSegments: 48,
    });
    g.translate(0, 0, depthOffset[i]);
    return g;
  });
  const geo = mergeGeos(geos);
  geo.center();
  const bump = liquidTexture();
  const mat = new THREE.MeshPhysicalMaterial({
    color: 0xf2f2f4, metalness: 1, roughness: 0.12,
    clearcoat: 1, clearcoatRoughness: 0.08,
    bumpMap: bump, bumpScale: 0.6,
    envMapIntensity: 1.4,
  });
  const logo = new THREE.Mesh(geo, mat);
  logo.scale.setScalar(0.04);
  const pivot = new THREE.Group();
  pivot.add(logo);
  pivot.rotation.set(-0.5, 0.25, -0.12);
  scene.add(pivot);

  // ---------- свет ----------
  const key = new THREE.SpotLight(0xffffff, 900, 60, 0.32, 0.6, 1.4);
  key.position.set(6, 14, 6);
  key.target = pivot;
  scene.add(key);
  const rim = new THREE.DirectionalLight(0xffffff, 1.2);
  rim.position.set(-6, -2, -4);
  scene.add(rim);

  // ---------- лучи ----------
  const rays = new THREE.Group();
  const beams = [
    beam(0.25, 3.4, 22, 0.55),
    beam(0.12, 2.0, 22, 0.45),
    beam(0.08, 1.2, 22, 0.6),
    beam(0.4, 4.6, 22, 0.22),
  ];
  const offsets = [[0, 0], [0.9, -0.4], [-0.8, 0.3], [0.2, 0.6]];
  beams.forEach((b, i) => { b.position.set(offsets[i][0], 0, offsets[i][1]); rays.add(b); });
  rays.position.set(4.6, 9.5, -1);
  rays.rotation.z = 0.48;
  rays.rotation.x = 0.05;
  scene.add(rays);

  // ---------- пыль в луче ----------
  const N = 420;
  const pos = new Float32Array(N * 3);
  const seed = new Float32Array(N);
  for (let i = 0; i < N; i++) {
    const t = Math.random();
    const r = Math.random() * (0.3 + t * 2.6);
    const a = Math.random() * Math.PI * 2;
    pos[i * 3] = Math.cos(a) * r;
    pos[i * 3 + 1] = -t * 18;
    pos[i * 3 + 2] = Math.sin(a) * r;
    seed[i] = Math.random() * 100;
  }
  const dustGeo = new THREE.BufferGeometry();
  dustGeo.setAttribute("position", new THREE.BufferAttribute(pos, 3));
  dustGeo.setAttribute("seed", new THREE.BufferAttribute(seed, 1));
  const dustMat = new THREE.ShaderMaterial({
    transparent: true, depthWrite: false, blending: THREE.AdditiveBlending,
    uniforms: { uTime: { value: 0 }, uPx: { value: renderer.getPixelRatio() } },
    vertexShader: `
      attribute float seed; uniform float uTime; uniform float uPx; varying float vA;
      void main() {
        vec3 p = position;
        p.x += sin(uTime * 0.25 + seed) * 0.25;
        p.z += cos(uTime * 0.2 + seed * 1.3) * 0.25;
        p.y += sin(uTime * 0.15 + seed * 0.7) * 0.35;
        vec4 mv = modelViewMatrix * vec4(p, 1.0);
        vA = 0.35 + 0.65 * abs(sin(uTime * 0.6 + seed));
        gl_PointSize = (1.2 + fract(seed) * 2.2) * uPx * (10.0 / -mv.z);
        gl_Position = projectionMatrix * mv;
      }`,
    fragmentShader: `
      varying float vA;
      void main() {
        float d = length(gl_PointCoord - 0.5);
        float a = smoothstep(0.5, 0.0, d) * vA * 0.7;
        gl_FragColor = vec4(vec3(1.0), a);
      }`,
  });
  const dust = new THREE.Points(dustGeo, dustMat);
  rays.add(dust);

  // ---------- состояние ----------
  const mouse = { x: 0, y: 0, tx: 0, ty: 0 };
  addEventListener("pointermove", (e) => {
    mouse.tx = e.clientX / innerWidth - 0.5;
    mouse.ty = e.clientY / innerHeight - 0.5;
  }, { passive: true });

  // mode: hero — логотип крупно справа; page — маленький и приглушённый
  const state = { mode: "hero", focus: 1, f: 1, scroll: 0, spin: 0, intro: 0 };

  function layout() {
    const w = innerWidth, h = innerHeight;
    renderer.setSize(w, h, false);
    camera.aspect = w / h;
    camera.updateProjectionMatrix();
  }
  addEventListener("resize", layout);
  layout();

  const clock = new THREE.Clock();
  let raf = 0, visible = true;
  document.addEventListener("visibilitychange", () => {
    visible = !document.hidden;
    if (visible) { clock.getDelta(); loop(); }
  });

  function loop() {
    if (!visible) return;
    raf = requestAnimationFrame(loop);
    const dt = Math.min(clock.getDelta(), 0.05);
    const t = clock.elapsedTime;
    const k = 1 - Math.exp(-dt * 4);

    mouse.x += (mouse.tx - mouse.x) * k;
    mouse.y += (mouse.ty - mouse.y) * k;
    state.f += (state.focus - state.f) * (1 - Math.exp(-dt * 2.5));
    state.intro = Math.min(1, state.intro + dt * 0.6);
    const ease = 1 - Math.pow(1 - state.intro, 4);

    const narrow = innerWidth < 900;
    const fit = Math.min(1, camera.aspect / 1.75);
    const heroX = narrow ? 0 : 3.4 * fit;
    const heroY = narrow ? 2.1 : 1.1;
    // Логотип стоит на своём месте в первом экране и уезжает вместе со страницей.
    // На остальных страницах он плавно гаснет и не висит над контентом.
    const viewH = 2 * camera.position.z * Math.tan(THREE.MathUtils.degToRad(camera.fov / 2));
    const scrollShift = (state.scroll / innerHeight) * viewH;
    const f = state.f;

    pivot.position.x = heroX;
    pivot.position.y = heroY + scrollShift;
    pivot.position.z = -(1 - ease) * 6;
    const s = (narrow ? 0.7 : 0.75 + fit * 0.25) * Math.max(0.0001, f);
    pivot.scale.setScalar(s * (0.6 + ease * 0.4));
    pivot.visible = f > 0.01;

    state.spin += dt * (reduced ? 0 : 0.18);
    pivot.rotation.y = THREE.MathUtils.clamp(0.15 + Math.sin(state.spin) * 0.25 + mouse.x * 0.35, -0.6, 0.6);
    pivot.rotation.x = -0.5 + mouse.y * 0.25;
    pivot.rotation.z = -0.12;

    rays.position.x = pivot.position.x + 2.3;
    rays.position.y = pivot.position.y + 8.8;
    rays.position.z = pivot.position.z - 1;
    rays.rotation.z = -0.24;

    const glow = ease * f;
    beams.forEach((b) => { b.material.uniforms.uTime.value = t; });
    beams[0].material.uniforms.uStrength.value = 0.55 * glow;
    beams[1].material.uniforms.uStrength.value = 0.45 * glow * (0.85 + Math.sin(t * 1.3) * 0.15);
    beams[2].material.uniforms.uStrength.value = 0.6 * glow * (0.8 + Math.sin(t * 0.9 + 1) * 0.2);
    beams[3].material.uniforms.uStrength.value = 0.22 * glow;
    dustMat.uniforms.uTime.value = t;
    key.intensity = 900 * glow;
    renderer.toneMappingExposure = 0.6 + 0.55 * ease;

    renderer.render(scene, camera);
  }
  loop();
  requestAnimationFrame(() => canvas.classList.add("ready"));

  return {
    setMode(mode) { state.mode = mode; state.focus = mode === "hero" ? 1 : 0; },
    setScroll(y) { state.scroll = y; },
    pulse() {},
    dispose() { cancelAnimationFrame(raf); renderer.dispose(); },
  };
}
