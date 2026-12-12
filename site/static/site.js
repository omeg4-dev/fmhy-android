(() => {
  const els = Array.from(document.querySelectorAll(".reveal"));
  if (!els.length) return;

  const showAll = () => {
    for (const el of els) el.classList.add("in");
  };

  const reduced = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  if (reduced || !("IntersectionObserver" in window)) {
    showAll();
    return;
  }

  let io = null;
  const revealVisible = () => {
    const vh = window.innerHeight || 900;
    for (const el of els) {
      if (!el.classList.contains("in") && el.getBoundingClientRect().top < vh) {
        el.classList.add("in");
        if (io) io.unobserve(el);
      }
    }
  };

  io = new IntersectionObserver(
    (entries) => {
      for (const entry of entries) {
        if (entry.isIntersecting) {
          entry.target.classList.add("in");
          io.unobserve(entry.target);
        }
      }
    },
    { rootMargin: "0px 0px -10% 0px" }
  );

  for (const el of els) io.observe(el);
  revealVisible();
  window.addEventListener("load", revealVisible, { once: true });
  window.addEventListener("hashchange", () => requestAnimationFrame(revealVisible));
})();
