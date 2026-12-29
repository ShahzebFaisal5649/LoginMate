// Draws a phone in three.js. The CSS phone stays in place if WebGL or the library is unavailable.
const stage = document.getElementById('stage');

function webglAvailable() {
  try {
    const canvas = document.createElement('canvas');
    return Boolean(canvas.getContext('webgl2'));
  } catch {
    return false;
  }
}

function roundedRect(THREE, w, h, r) {
  const x = -w / 2, y = -h / 2;
  const s = new THREE.Shape();
  s.moveTo(x + r, y);
  s.lineTo(x + w - r, y);
  s.quadraticCurveTo(x + w, y, x + w, y + r);
  s.lineTo(x + w, y + h - r);
  s.quadraticCurveTo(x + w, y + h, x + w - r, y + h);
  s.lineTo(x + r, y + h);
  s.quadraticCurveTo(x, y + h, x, y + h - r);
  s.lineTo(x, y + r);
  s.quadraticCurveTo(x, y, x + r, y);
  return s;
}

function screenCanvas() {
  const c = document.createElement('canvas');
  c.width = 540;
  c.height = 1140;
  const g = c.getContext('2d');
  const box = (x, y, w, h, r, fill, stroke) => {
    g.beginPath();
    g.roundRect(x, y, w, h, r);
    if (fill) { g.fillStyle = fill; g.fill(); }
    if (stroke) { g.strokeStyle = stroke; g.lineWidth = 3; g.stroke(); }
  };
  const text = (value, x, y, size, color, weight = 400, align = 'left') => {
    g.fillStyle = color;
    g.textAlign = align;
    g.font = `${weight} ${size}px system-ui, sans-serif`;
    g.fillText(value, x, y);
  };
  box(0, 0, 540, 1140, 0, '#f6f4ef');
  box(50, 190, 130, 130, 38, '#0f5d4e');
  box(95, 250, 40, 36, 6, '#f6f4ef');
  g.beginPath();
  g.arc(115, 250, 14, Math.PI, 0);
  g.strokeStyle = '#f6f4ef';
  g.lineWidth = 8;
  g.stroke();
  text('Welcome back', 50, 415, 52, '#17201d', 700);
  text('Private notes, kept on this phone.', 50, 468, 27, '#55635e');
  box(50, 520, 440, 100, 12, null, '#8f9a95');
  text('Username', 76, 580, 30, '#55635e');
  box(50, 650, 440, 100, 12, null, '#8f9a95');
  text('Password', 76, 710, 30, '#55635e');
  box(50, 810, 440, 92, 46, '#0f5d4e');
  text('Sign in', 270, 867, 31, '#ffffff', 600, 'center');
  box(50, 922, 440, 92, 46, null, '#0f5d4e');
  text('Sign in with fingerprint', 270, 979, 29, '#0f5d4e', 600, 'center');
  return c;
}

async function start() {
  if (!webglAvailable()) return;
  const THREE = await import('https://cdn.jsdelivr.net/npm/three@0.170.0/build/three.module.min.js');

  const renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true });
  renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2));
  renderer.domElement.setAttribute('role', 'img');
  renderer.domElement.setAttribute('aria-label', 'Three-dimensional phone showing an illustration of the sign-in screen');
  const scene = new THREE.Scene();
  const camera = new THREE.PerspectiveCamera(32, 1, 0.1, 100);
  camera.position.z = 11;

  scene.add(new THREE.HemisphereLight(0xffffff, 0x223330, 2.2));
  const light = new THREE.DirectionalLight(0xffffff, 1.6);
  light.position.set(3, 4, 6);
  scene.add(light);

  const phone = new THREE.Group();
  const body = new THREE.ExtrudeGeometry(roundedRect(THREE, 2.75, 5.7, 0.42),
    { depth: 0.24, bevelEnabled: true, bevelSize: 0.05, bevelThickness: 0.05, bevelSegments: 4, curveSegments: 24 });
  body.center();
  phone.add(new THREE.Mesh(body, new THREE.MeshStandardMaterial({ color: 0x26312e, metalness: 0.6, roughness: 0.35 })));

  const face = new THREE.ShapeGeometry(roundedRect(THREE, 2.55, 5.45, 0.32), 24);
  const uv = face.attributes.uv;
  const position = face.attributes.position;
  for (let i = 0; i < uv.count; i++) {
    uv.setXY(i, position.getX(i) / 2.55 + 0.5, position.getY(i) / 5.45 + 0.5);
  }
  const texture = new THREE.CanvasTexture(screenCanvas());
  texture.colorSpace = THREE.SRGBColorSpace;
  texture.anisotropy = 8;
  const screen = new THREE.Mesh(face, new THREE.MeshBasicMaterial({ map: texture }));
  screen.position.z = 0.176;
  phone.add(screen);

  const lens = new THREE.Mesh(new THREE.CircleGeometry(0.07, 24), new THREE.MeshBasicMaterial({ color: 0x111614 }));
  lens.position.set(0, 2.52, 0.18);
  phone.add(lens);
  const bump = new THREE.Mesh(new THREE.BoxGeometry(0.8, 1.1, 0.08),
    new THREE.MeshStandardMaterial({ color: 0x0f5d4e, roughness: 0.4 }));
  bump.position.set(0.6, 1.9, -0.2);
  phone.add(bump);
  scene.add(phone);

  stage.replaceChildren(renderer.domElement);
  const still = window.matchMedia('(prefers-reduced-motion: reduce)');
  let turn = -0.35, dragging = false, lastX = 0, visible = true;

  const draw = (time = 0) => {
    phone.rotation.y = turn + (still.matches || dragging ? 0 : Math.sin(time / 1800) * 0.22);
    phone.rotation.x = 0.04;
    phone.position.y = still.matches ? 0 : Math.sin(time / 1400) * 0.07;
    renderer.render(scene, camera);
  };
  const loop = () => renderer.setAnimationLoop(visible && !still.matches ? draw : null);
  const resize = () => {
    const { width, height } = stage.getBoundingClientRect();
    renderer.setSize(width, height, false);
    camera.aspect = width / height;
    camera.updateProjectionMatrix();
    draw();
  };

  renderer.domElement.addEventListener('pointerdown', (e) => {
    dragging = true;
    lastX = e.clientX;
    renderer.domElement.setPointerCapture(e.pointerId);
  });
  renderer.domElement.addEventListener('pointermove', (e) => {
    if (!dragging) return;
    turn += (e.clientX - lastX) * 0.01;
    lastX = e.clientX;
    draw();
  });
  for (const type of ['pointerup', 'pointercancel']) {
    renderer.domElement.addEventListener(type, () => { dragging = false; });
  }
  new ResizeObserver(resize).observe(stage);
  new IntersectionObserver(([entry]) => { visible = entry.isIntersecting; loop(); }).observe(stage);
  still.addEventListener('change', () => { loop(); draw(); });
  resize();
  loop();
}

start().catch((error) => console.warn('3D phone not shown:', error));
