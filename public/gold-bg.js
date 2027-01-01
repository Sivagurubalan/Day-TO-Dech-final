/* Lightweight GPU-friendly animated golden filament backdrop inspired by Ambrel Grid */
(() => {
  const cv = document.getElementById("gold-bg");
  if (!cv) return;
  const ctx = cv.getContext("2d");
  if (!ctx) return;

  const RM = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  let w = 0, h = 0, dpr = 1;
  const STRANDS = 44;
  const strands = Array.from({ length: STRANDS }, (_, i) => ({
    offset: (i / (STRANDS - 1)) * 2 - 1,
    speed: 0.25 + ((i * 37) % 100) / 140,
    phase: i * 0.41,
    amp: 0.16 + ((i * 19) % 45) / 100,
    alpha: 0.08 + ((i * 29) % 60) / 260,
    width: 0.7 + ((i * 13) % 10) / 9,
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

  function draw(t) {
    const isLight = document.documentElement.getAttribute("data-theme") === "light";
    ctx.clearRect(0, 0, w, h);

    // Soft origin glow on the right edge matching Ambrel Grid composition
    const gx = w * 0.92;
    const gy = h * 0.42;
    const rad = Math.max(w, h) * 0.55;
    const glow = ctx.createRadialGradient(gx, gy, 0, gx, gy, rad);
    if (isLight) {
      glow.addColorStop(0, "rgba(212, 166, 74, 0.14)");
      glow.addColorStop(1, "rgba(212, 166, 74, 0)");
    } else {
      glow.addColorStop(0, "rgba(231, 189, 100, 0.16)");
      glow.addColorStop(0.45, "rgba(165, 110, 54, 0.07)");
      glow.addColorStop(1, "rgba(14, 9, 4, 0)");
    }
    ctx.fillStyle = glow;
    ctx.fillRect(0, 0, w, h);

    ctx.lineCap = "round";
    for (let i = 0; i < strands.length; i++) {
      const s = strands[i];
      const grad = ctx.createLinearGradient(w, gy, w * 0.15, h * (0.5 + s.offset * 0.45));
      if (isLight) {
        grad.addColorStop(0, `rgba(185, 135, 63, ${s.alpha * 0.7})`);
        grad.addColorStop(0.55, `rgba(165, 110, 54, ${s.alpha * 0.35})`);
        grad.addColorStop(1, "rgba(165, 110, 54, 0)");
      } else {
        grad.addColorStop(0, `rgba(247, 230, 196, ${s.alpha * 1.15})`);
        grad.addColorStop(0.45, `rgba(231, 189, 100, ${s.alpha * 0.75})`);
        grad.addColorStop(1, "rgba(165, 110, 54, 0)");
      }

      ctx.strokeStyle = grad;
      ctx.lineWidth = s.width;
      ctx.beginPath();
      const x0 = w + 30;
      const y0 = gy + s.offset * 24;
      const c1x = w * 0.68;
      const c1y = gy + s.offset * h * 0.38 + Math.sin(t * 0.45 * s.speed + s.phase) * h * 0.06 * s.amp;
      const c2x = w * 0.42;
      const c2y = h * (0.5 + s.offset * 0.56) + Math.cos(t * 0.38 * s.speed + s.phase) * h * 0.08 * s.amp;
      const x3 = w * 0.08;
      const y3 = h * (0.5 + s.offset * 0.72) + Math.sin(t * 0.25 + s.phase) * 28;
      ctx.moveTo(x0, y0);
      ctx.bezierCurveTo(c1x, c1y, c2x, c2y, x3, y3);
      ctx.stroke();
    }
  }

  resize();
  window.addEventListener("resize", resize);
  if (RM) {
    draw(0);
    return;
  }

  let raf = null;
  function loop(now) {
    if (!document.hidden) draw(now / 1000);
    raf = requestAnimationFrame(loop);
  }
  raf = requestAnimationFrame(loop);
  document.addEventListener("visibilitychange", () => {
    if (!document.hidden && !raf) raf = requestAnimationFrame(loop);
  });
})();
