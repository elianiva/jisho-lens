const reduce = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
const heart = `<svg viewBox="-4 -4 8 7.5" fill="currentColor"><path d="M0 2.2C-3.6-.2-2.2-3.2 0-1.3 2.2-3.2 3.6-.2 0 2.2Z"/></svg>`;

/** Brings every cat on the page to life, as the app's Mascot does. */
export function wakeCats() {
  for (const cat of document.querySelectorAll<HTMLElement>("[data-cat]")) {
    const face = cat.querySelector<SVGGElement>(".cat-face")!;
    const ears = cat.querySelectorAll<SVGGElement>(".cat-ear");
    const hearts = cat.querySelector<HTMLElement>(".cat-hearts")!;
    const nya = cat.querySelector<HTMLElement>(".cat-nya")!;
    let streak = 0;
    let last = 0;
    let settle = 0;
    let petted = 0;

    cat.addEventListener("click", () => {
      const now = performance.now();
      streak = now - last < 1500 ? streak + 1 : 1;
      last = now;
      if (reduce) return;
      cat.classList.remove("is-petted");
      void cat.offsetWidth;
      cat.classList.add("is-petted");
      clearTimeout(petted);
      petted = window.setTimeout(() => cat.classList.remove("is-petted"), 1400);
      // Three hearts float up, each a little after the one before.
      for (let index = 0; index < 3; index++) {
        const span = document.createElement("span");
        span.className = "cat-heart";
        span.innerHTML = heart;
        span.style.left = `${38 + (index - 1) * 14}%`;
        span.style.top = "10%";
        span.style.animationDelay = `${index * 0.14}s`;
        span.style.setProperty("--sway", `${(index - 1) * 80}%`);
        span.addEventListener("animationend", () => span.remove());
        hearts.append(span);
      }
      // A fifth pet in a row makes it talk.
      if (streak % 5 === 0) {
        nya.classList.remove("say");
        void nya.offsetWidth;
        nya.classList.add("say");
      }
    });

    if (reduce) continue;

    // The face turns toward the pointer, then drifts back after a while.
    window.addEventListener(
      "pointermove",
      (event) => {
        const box = cat.getBoundingClientRect();
        const dx = event.clientX - (box.left + box.width / 2);
        const dy = event.clientY - (box.top + box.height / 2);
        const distance = Math.hypot(dx, dy);
        if (distance < 1) return;
        const pull = Math.min(1, distance / 600 + 0.35);
        face.style.translate = `${(dx / distance) * pull * 5}px ${(dy / distance) * pull * 3}px`;
        clearTimeout(settle);
        settle = window.setTimeout(() => (face.style.translate = ""), 2600);
      },
      { passive: true },
    );

    // Now and then one ear flicks back.
    const flick = () => {
      const ear = ears[Math.floor(Math.random() * ears.length)];
      ear.classList.add("flick");
      setTimeout(() => ear.classList.remove("flick"), 140);
      setTimeout(flick, 3200 + Math.random() * 4800);
    };
    setTimeout(flick, 3200 + Math.random() * 4800);
  }
}
