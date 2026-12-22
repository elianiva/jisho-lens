/** Adds `in` to each element the first time it scrolls into view, then calls `onEnter`. */
export function arrive(selector: string, onEnter?: (el: Element) => void) {
  const seen = new IntersectionObserver(
    (entries) => {
      for (const entry of entries) {
        if (!entry.isIntersecting) continue;
        entry.target.classList.add("in");
        onEnter?.(entry.target);
        seen.unobserve(entry.target);
      }
    },
    { rootMargin: "0px 0px -5% 0px" },
  );
  document.querySelectorAll(selector).forEach((el) => seen.observe(el));
}
