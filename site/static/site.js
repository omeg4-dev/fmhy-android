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
