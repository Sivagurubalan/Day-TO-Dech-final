/* Day-2-Dech — Cinematic Ambient Background Motion Engine
   Strictly operates behind the existing UI (pointer-events: none, z-index: 0).
   Features:
   - Multi-layer organic liquid light fields (obsidian-gold palette preserved)
   - Depth-layered flowing golden filaments with non-harmonic drift
   - Restrained sparse atmospheric micro-particles
   - Smooth inertia cursor-responsive ambient light (desktop only)
   - Gentle scroll-linked parallax (zero scroll hijacking)
   - Full prefers-reduced-motion static fallback & hidden-tab pause */
(() => {
  const cv = document.getElementById("gold-bg");
  if (!cv) return;
  const ctx = cv.getContext("2d", { alpha: true });
  if (!ctx) return;

  const RM = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  const isFinePointer = window.matchMedia("(hover: hover) and (pointer: fine)").matches;

  let w = 0, h = 0, dpr = 1;
  let scrollTarget = 0, scrollSmooth = 0;

  // Inertial ambient cursor state (desktop only)
  const pointer = { tx: 0.78, ty: 0.38, x: 0.78, y: 0.38, active: false };

  // Depth-layered golden filaments (far / mid / near)
  const STRAND_COUNT = 48;
  const strands = Array.from({ length: STRAND_COUNT }, (_, i) => {
    const depth = (i % 3) / 2; // 0 = far, 0.5 = mid, 1 = near
    return {
      offset: (i / (STRAND_COUNT - 1)) * 2 - 1,
      depth,
      speed: 0.14 + ((i * 37) % 100) / 220,
      phaseA: i * 0.43,
      phaseB: i * 0.79,
      amp: 0.12 + ((i * 19) % 42) / 110,
      alpha: 0.045 + depth * 0.065 + ((i * 29) % 50) / 420,
      width: 0.55 + depth * 0.75 + ((i * 13) % 8) / 14,
    };
  });

  // Sparse, ultra-restrained micro-particles (art-directed atmospheric dust)
  const PARTICLE_COUNT = 36;
  const particles = Array.from({ length: PARTICLE_COUNT }, (_, i) => ({
    x: ((i * 73.13) % 100) / 100,
    y: ((i * 41.71) % 100) / 100,
    r: 0.7 + ((i * 17) % 12) / 10,
    vx: (((i * 23) % 11) - 5) * 0.000018,
    vy: -0.000024 - ((i * 13) % 10) * 0.000005,
    baseAlpha: 0.055 + ((i * 29) % 15) / 110,
    twinkleFreq: 0.35 + ((i * 11) % 10) * 0.08,
    twinklePhase: i * 1.17,
    depth: 0.3 + ((i * 19) % 7) * 0.1,
  }));

  function resize() {
    dpr = Math.min(window.devicePixelRatio || 1, 1.5);
    w = window.innerWidth;
    h = window.innerHeight;
    cv.width = Math.round(w * dpr);
    cv.height = Math.round(h * dpr);
    cv.style.width = w + "px";
    cv.style.height = h + "px";
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  }

  function drawLightField(cx, cy, radius, stops) {
    const g = ctx.createRadialGradient(cx, cy, 0, cx, cy, radius);
    for (const [pos, col] of stops) g.addColorStop(pos, col);
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, w, h);
  }

  function draw(t, dtSec) {
    const isLight = document.documentElement.getAttribute("data-theme") === "light";
    ctx.clearRect(0, 0, w, h);

    // Smooth inertia for cursor & scroll parallax
    const ease = 1 - Math.exp(-dtSec * 2.1);
    const scrollEase = 1 - Math.exp(-dtSec * 4.5);
    if (!pointer.active || !isFinePointer) {
      pointer.tx = 0.8 + Math.sin(t * 0.09) * 0.08;
      pointer.ty = 0.38 + Math.cos(t * 0.07) * 0.09;
    }
    pointer.x += (pointer.tx - pointer.x) * ease;
    pointer.y += (pointer.ty - pointer.y) * ease;
    scrollSmooth += (scrollTarget - scrollSmooth) * scrollEase;

    const parallaxX = (pointer.x - 0.5) * 42;
    const parallaxY = (pointer.y - 0.5) * 28;
    const scrollShift = Math.min(140, scrollSmooth * 0.065);
    const maxDim = Math.max(w, h);

    // 1. Multi-layer organic liquid light fields (slow non-harmonic drift)
    const f1x = w * (0.82 + Math.sin(t * 0.085) * 0.07) + parallaxX * 0.55;
    const f1y = h * (0.34 + Math.cos(t * 0.068) * 0.08) + parallaxY * 0.45 - scrollShift * 0.45;
    const f2x = w * (0.24 + Math.cos(t * 0.061 + 1.4) * 0.08) - parallaxX * 0.25;
    const f2y = h * (0.76 + Math.sin(t * 0.053 + 0.8) * 0.07) + parallaxY * 0.2 - scrollShift * 0.25;
    const f3x = w * pointer.x;
    const f3y = h * pointer.y - scrollShift * 0.15;

    if (isLight) {
      drawLightField(f1x, f1y, maxDim * 0.62, [
        [0, "rgba(212, 166, 74, 0.13)"],
        [0.45, "rgba(185, 135, 63, 0.05)"],
        [1, "rgba(185, 135, 63, 0)"],
      ]);
      drawLightField(f2x, f2y, maxDim * 0.55, [
        [0, "rgba(165, 110, 54, 0.08)"],
        [1, "rgba(165, 110, 54, 0)"],
      ]);
      drawLightField(f3x, f3y, maxDim * 0.36, [
        [0, "rgba(231, 189, 100, 0.08)"],
        [1, "rgba(231, 189, 100, 0)"],
      ]);
    } else {
      drawLightField(f1x, f1y, maxDim * 0.64, [
        [0, "rgba(231, 189, 100, 0.14)"],
        [0.42, "rgba(165, 110, 54, 0.065)"],
        [1, "rgba(14, 9, 4, 0)"],
      ]);
      drawLightField(f2x, f2y, maxDim * 0.58, [
        [0, "rgba(165, 110, 54, 0.095)"],
        [0.5, "rgba(92, 58, 24, 0.04)"],
        [1, "rgba(14, 9, 4, 0)"],
      ]);
      drawLightField(f3x, f3y, maxDim * 0.4, [
        [0, "rgba(247, 230, 196, 0.07)"],
        [0.55, "rgba(231, 189, 100, 0.025)"],
        [1, "rgba(14, 9, 4, 0)"],
      ]);
    }

    // 2. Depth-layered flowing golden filaments
    ctx.lineCap = "round";
    const originY = h * 0.42 - scrollShift * 0.32 + parallaxY * 0.35;
    for (let i = 0; i < strands.length; i++) {
      const s = strands[i];
      const breathe = 0.85 + 0.15 * Math.sin(t * 0.32 + s.phaseB);
      const a = s.alpha * breathe;
      const dMul = 0.35 + s.depth * 0.65;

      const grad = ctx.createLinearGradient(w, originY, w * 0.1, h * (0.5 + s.offset * 0.48));
      if (isLight) {
        grad.addColorStop(0, `rgba(185, 135, 63, ${a * 0.65})`);
        grad.addColorStop(0.55, `rgba(165, 110, 54, ${a * 0.28})`);
        grad.addColorStop(1, "rgba(165, 110, 54, 0)");
      } else {
        grad.addColorStop(0, `rgba(247, 230, 196, ${a * 1.1})`);
        grad.addColorStop(0.45, `rgba(231, 189, 100, ${a * 0.68})`);
        grad.addColorStop(1, "rgba(165, 110, 54, 0)");
      }

      ctx.strokeStyle = grad;
      ctx.lineWidth = s.width;
      ctx.beginPath();

      const x0 = w + 36;
      const y0 = originY + s.offset * 22;
      const c1x = w * 0.68 + parallaxX * 0.25 * dMul;
      const c1y = originY + s.offset * h * 0.36 + (Math.sin(t * 0.38 * s.speed + s.phaseA) * 0.7 + Math.sin(t * 0.21 + s.phaseB) * 0.3) * h * 0.065 * s.amp;
      const c2x = w * 0.4 + parallaxX * 0.42 * dMul;
      const c2y = h * (0.5 + s.offset * 0.56) - scrollShift * 0.18 * dMul + Math.cos(t * 0.31 * s.speed + s.phaseA) * h * 0.08 * s.amp;
      const x3 = w * 0.05;
      const y3 = h * (0.5 + s.offset * 0.72) - scrollShift * 0.12 * dMul + Math.sin(t * 0.19 + s.phaseB) * 32;

      ctx.moveTo(x0, y0);
      ctx.bezierCurveTo(c1x, c1y, c2x, c2y, x3, y3);
      ctx.stroke();
    }

    // 3. Restrained atmospheric micro-particles
    for (let i = 0; i < particles.length; i++) {
      const p = particles[i];
      if (!RM) {
        p.x = (p.x + p.vx * (dtSec * 60) + 1) % 1;
        p.y = (p.y + p.vy * (dtSec * 60) + 1) % 1;
      }
      const px = p.x * w + parallaxX * 0.2 * p.depth;
      const py = p.y * h - scrollShift * 0.22 * p.depth + parallaxY * 0.15 * p.depth;
      const wrappedY = ((py % h) + h) % h;
      const twinkle = 0.6 + 0.4 * Math.sin(t * p.twinkleFreq + p.twinklePhase);
      const alpha = p.baseAlpha * twinkle * (isLight ? 0.55 : 1);

      ctx.fillStyle = isLight
        ? `rgba(165, 110, 54, ${alpha})`
        : `rgba(247, 230, 196, ${alpha})`;
      ctx.beginPath();
      ctx.arc(px, wrappedY, p.r, 0, Math.PI * 2);
      ctx.fill();
    }
  }

  resize();
  window.addEventListener("resize", resize, { passive: true });
  window.addEventListener("scroll", () => {
    scrollTarget = window.scrollY || 0;
  }, { passive: true });

  if (isFinePointer) {
    window.addEventListener("pointermove", (e) => {
      pointer.tx = Math.min(1, Math.max(0, e.clientX / Math.max(1, w)));
      pointer.ty = Math.min(1, Math.max(0, e.clientY / Math.max(1, h)));
      pointer.active = true;
    }, { passive: true });
    document.addEventListener("pointerleave", () => {
      pointer.active = false;
    });
  }

  if (RM) {
    draw(0, 0.016);
    return;
  }

  let raf = null;
  let last = performance.now();
  function loop(now) {
    const dtSec = Math.min(0.06, Math.max(0.001, (now - last) / 1000));
    last = now;
    if (!document.hidden) draw(now / 1000, dtSec);
    raf = requestAnimationFrame(loop);
  }
  raf = requestAnimationFrame(loop);
})();
