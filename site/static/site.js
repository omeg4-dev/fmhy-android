(() => {
  const tour = document.querySelector("[data-tour]");
  if (!tour) return;
  const stageImgs = tour.querySelectorAll(".tour-phone img[data-ch]");
  const dots = tour.querySelectorAll(".tour-dots li[data-ch]");
  const chapters = tour.querySelectorAll(".chapter[data-ch]");

  const activate = (ch) => {
    tour.dataset.active = ch;
    for (const img of stageImgs) {
      img.classList.toggle("is-on", img.dataset.ch === ch);
    }
    for (const dot of dots) {
      const on = dot.dataset.ch === ch;
      dot.classList.toggle("is-on", on);
      const link = dot.querySelector("a");
      if (link) {
        if (on) link.setAttribute("aria-current", "true");
        else link.removeAttribute("aria-current");
      }
    }
  };

  let hashGuardUntil = 0;
  const syncFromHash = () => {
    const m = /^#ch-([1-5])$/.exec(location.hash);
    if (m) {
      hashGuardUntil = Date.now() + 300;
      activate(m[1]);
      return true;
    }
    return false;
  };

  if (!syncFromHash()) activate("1");
  window.addEventListener("hashchange", syncFromHash);

  if (!("IntersectionObserver" in window)) return;
  const io = new IntersectionObserver(
    (entries) => {
      if (Date.now() < hashGuardUntil) return;
      for (const entry of entries) {
        if (entry.isIntersecting) activate(entry.target.dataset.ch);
      }
    },
    { rootMargin: "-45% 0px -45% 0px", threshold: 0 }
  );
  for (const ch of chapters) io.observe(ch);
})();

(() => {
  if (!navigator.clipboard || typeof navigator.clipboard.writeText !== "function") return;
  for (const btn of document.querySelectorAll("[data-copy-target]")) {
    const target = document.getElementById(btn.dataset.copyTarget);
    if (!target) continue;
    btn.hidden = false;
    const status = btn.parentElement ? btn.parentElement.querySelector(".copy-status") : null;
    let timer = 0;
    btn.addEventListener("click", () => {
      clearTimeout(timer);
      navigator.clipboard.writeText(target.textContent.trim()).then(
        () => {
          btn.textContent = "Copied";
          if (status) status.textContent = "Copied";
          timer = setTimeout(() => {
            btn.textContent = "Copy";
            if (status) status.textContent = "";
          }, 1500);
        },
        () => {
          btn.textContent = "Copy failed";
          if (status) status.textContent = "Copy failed";
          timer = setTimeout(() => {
            btn.textContent = "Copy";
            if (status) status.textContent = "";
          }, 1500);
        }
      );
    });
  }
})();
