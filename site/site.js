"use strict";

const find = selector => document.querySelector(selector);
const all = selector => [...document.querySelectorAll(selector)];
const scene = find(".scene");
const frames = all(".film button");
const auto = find(".auto");
const demo = find("#demo");
const reduceMotion = matchMedia("(prefers-reduced-motion: reduce)");
let current = 0;
let requested = 0;
let timer;
let transfer;

function play(enabled) {
  clearInterval(timer);
  timer = enabled ? setInterval(() => showFrame(requested + 1), 5500) : null;
  auto.setAttribute("aria-pressed", enabled);
  find(".auto-label").textContent = enabled ? "Wstrzymaj pokaz" : "Pokaz slajdów";
  find(".caption").setAttribute("aria-live", enabled ? "off" : "polite");
}

async function showFrame(index) {
  const next = (index + frames.length) % frames.length;
  requested = next;
  if (next === current) {
    find(".title").textContent = frames[current].dataset.title;
    return;
  }

  const frame = frames[next];
  const photo = new Image();
  photo.src = frame.dataset.src;
  photo.alt = "";
  try {
    await photo.decode();
  } catch {
    if (requested === next) {
      play(false);
      find(".title").textContent = "Nie udało się wczytać kadru";
      requested = current;
    }
    return;
  }
  // An earlier download can finish after a second swipe.
  if (requested !== next || current === next) return;
  const previous = scene.lastElementChild;
  previous.classList.remove("enter");
  photo.className = "enter";
  scene.replaceChildren(previous, photo);
  if (reduceMotion.matches) previous.remove();
  else photo.addEventListener("animationend", () => {
    previous.remove();
    photo.classList.remove("enter");
  }, { once: true });
  frames[current].setAttribute("aria-pressed", false);
  frame.setAttribute("aria-pressed", true);
  main.dataset.tone = frame.dataset.tone;
  current = next;
  find(".counter b").textContent = String(current + 1).padStart(2, "0");
  find(".title").textContent = frame.dataset.title;
}

function selectFrame(index) {
  play(false);
  showFrame(index);
}
frames.forEach((frame, i) => frame.onclick = () => selectFrame(i));
find(".prev").onclick = () => selectFrame(requested - 1);
find(".next").onclick = () => selectFrame(requested + 1);
auto.onclick = () => play(!timer);
document.addEventListener("visibilitychange", () => {
  if (document.hidden) play(false);
});

const main = find("main");
main.addEventListener("pointermove", event => {
  if (event.pointerType !== "mouse" || reduceMotion.matches) return;
  scene.style.setProperty("--shift-x", (0.5 - event.clientX / innerWidth) * 1.4 + "%");
  scene.style.setProperty("--shift-y", (0.5 - event.clientY / innerHeight) * 2.4 + "%");
});
main.addEventListener("pointerleave", () => {
  scene.style.removeProperty("--shift-x");
  scene.style.removeProperty("--shift-y");
});

let start;
main.addEventListener("pointerdown", event => {
  start = event.isPrimary && event.pointerType !== "mouse" ? event : null;
});
main.addEventListener("pointercancel", () => start = null);
main.addEventListener("pointerup", event => {
  if (!start) return;
  const dx = event.clientX - start.clientX;
  const dy = event.clientY - start.clientY;
  start = null;
  if (Math.abs(dx) > Math.max(45, Math.abs(dy) * 2)) {
    main.addEventListener("click", e => {
      e.preventDefault();
      e.stopPropagation();
    }, { capture: true, once: true, signal: AbortSignal.timeout(350) });
    selectFrame(requested - Math.sign(dx));
  }
});

const tabs = all(".selector button");
function selectScreen(index) {
  tabs.forEach((tab, i) => tab.setAttribute("aria-pressed", i === index));
  all(".tour article").forEach((item, i) => item.hidden = i !== index);
}
tabs.forEach((tab, i) => tab.onclick = () => selectScreen(i));
document.addEventListener("keydown", event => {
  if (event.altKey || event.ctrlKey || event.metaKey) return;
  const delta = { ArrowLeft: -1, ArrowRight: 1 }[event.key];
  if (!delta) return;
  if (find("#features").open) {
    const i = tabs.findIndex(tab => tab.getAttribute("aria-pressed") === "true");
    const next = (i + delta + tabs.length) % tabs.length;
    selectScreen(next);
    tabs[next].focus();
  } else if (!find("dialog[open]")) {
    selectFrame(requested + delta);
    if (frames.includes(document.activeElement)) frames[requested].focus();
  }
});

const send = find(".send");
const again = find(".again");
function setTransfer(step) {
  demo.classList.toggle("sending", step === 1);
  demo.classList.toggle("received", step === 2);
  all("#demo p").forEach((p, i) => p.hidden = step !== i);
  send.disabled = step === 1;
  send.hidden = step === 2;
  again.hidden = step !== 2;
}
send.onclick = () => {
  setTransfer(1);
  transfer = setTimeout(() => {
    setTransfer(2);
    if (document.activeElement === document.body || document.activeElement === send) again.focus();
  }, reduceMotion.matches ? 800 : 1850);
};
again.onclick = () => {
  setTransfer(0);
  send.focus();
};
demo.addEventListener("close", () => clearTimeout(transfer));

all("[data-open]").forEach(link => link.onclick = event => {
  if (link.href && (event.ctrlKey || event.metaKey || event.shiftKey)) return;
  event.preventDefault();
  play(false);
  requested = current;
  find("dialog[open]")?.close();
  const dialog = document.getElementById(link.dataset.open);
  if (dialog === demo) {
    setTransfer(0);
    all(".stage img").forEach(img => img.src = frames[current].dataset.src);
  }
  dialog.showModal();
  dialog.scrollTop = 0;
});
all("dialog").forEach(dialog => {
  dialog.querySelector(".close").onclick = () => dialog.close();
  dialog.onclick = event => {
    const box = dialog.getBoundingClientRect();
    if (event.target === dialog && (event.clientX < box.left || event.clientX > box.right ||
        event.clientY < box.top || event.clientY > box.bottom)) dialog.close();
  };
});
find(".demo-link").hidden = false;
find(".reel").hidden = false;
