(() => {
  if (window !== window.top || window.monopolyOdishaAndroid) return;
  window.monopolyOdishaAndroid = true;

  const settingsIcon = '<svg class="icon" aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M4 6h4m4 0h8M4 12h10m4 0h2M4 18h6m4 0h6"/><circle cx="10" cy="6" r="2"/><circle cx="16" cy="12" r="2"/><circle cx="12" cy="18" r="2"/></svg>';

  function adaptSettingsButtons(target) {
    for (const button of target.querySelectorAll("[data-theme-toggle]")) {
      if (button.dataset.androidSettings) continue;
      button.dataset.androidSettings = "true";
      button.removeAttribute("data-theme-toggle");
      button.removeAttribute("aria-pressed");
      button.setAttribute("aria-label", "Game settings");
      button.title = "Game settings";
      button.innerHTML = settingsIcon + (button.classList.contains("theme-menu-toggle")
        ? "<span><strong>Game settings</strong></span>" : "");
    }
  }

  function mount() {
    const skin = document.createElement("style");
    skin.textContent = `
      :root[data-theme="light"] {
        --paper: #f8ebcf; --surface: #fff7e2; --ink: #182f25; --muted: #4d5c4d;
        --line: #a6ac83; --blue: #366747; --blue-ink: #28593f; --blue-tint: #e2e9ce;
        --doodle-paper: #e8eccf; --doodle-ink: #487259; --table-edge: #455c48;
        --doodle-opacity: .36; --table-felt: #e6dfc3; --board-frame: #fff7e2;
      }
      :root[data-theme="dark"] {
        --paper: #172e27; --surface: #264338; --ink: #fff4d8; --muted: #c1d6c5;
        --line: #6a8776; --blue: #c5dcb9; --blue-ink: #e1eeca; --blue-tint: #3b5745;
        --dark-bar: #203a30; --dark-inset: #172e27; --dark-hover: #355549;
        --dark-edge: #6a8776; --dark-focus: #f1d391;
        --doodle-paper: #284337; --doodle-ink: #98c1a2; --table-edge: #0e201a;
        --doodle-opacity: .42; --table-felt: #1c352c; --board-frame: #345247;
      }
      :root[data-theme] {
        --android-landmarks: url("LANDMARK_DOODLES_URL");
      }
      :root[data-theme] :is(.site-header, .board-toolbar, .match-dock) {
        background: var(--surface);
      }
      :root[data-theme] .board-viewport {
        background: var(--table-felt);
      }
      :root[data-theme] .board-world {
        background: var(--board-frame);
        box-shadow: inset 0 0 0 1px var(--line), 0 5px 12px #14221933;
      }
      :root[data-theme] :is(.board-center, .invite-board) {
        background: var(--doodle-paper);
      }
      :root[data-theme] :is(.board-center, .invite-board)::before {
        background: var(--doodle-ink);
        mix-blend-mode: normal;
        filter: none;
        -webkit-mask: var(--android-landmarks) center / contain no-repeat;
        mask: var(--android-landmarks) center / contain no-repeat;
        opacity: var(--doodle-opacity);
      }
      :root[data-theme] .board-center::before { inset: 4%; }
      :root[data-theme] .invite-board::before { inset: 0 -9% 0 44%; }
      :root[data-theme] .btn.btn-primary {
        background: #a53825; border-color: #612d1e; color: #fff4d8;
      }
      :root[data-theme] .btn.btn-primary:not(:disabled):hover {
        background: #8f2c20; border-color: #612d1e;
      }
      :root[data-theme] :is(.turn-panel, .lobby-start, .invite-ticket) .btn-primary {
        box-shadow: 0 3px 0 #612d1e;
      }
      :root[data-theme] .deck {
        box-shadow: 2px 3px 0 var(--surface), 3px 4px 0 var(--table-edge);
      }
      :root[data-theme] .die {
        background: #a53825; border-color: #612d1e;
      }
      :root[data-theme] .die i { background: #fff4d8; }
      .invite-ticket .room-code { letter-spacing: .065em; }
      .lobby-copy h1, .match-brand, .board-title {
        font-family: Georgia, serif; font-weight: 750; letter-spacing: -.035em;
      }
    `;
    document.head.append(skin);

    const observer = new MutationObserver((mutations) => {
      for (const mutation of mutations) adaptSettingsButtons(mutation.target);
    });
    for (const slot of document.querySelectorAll("#site-header, #modal-content")) {
      adaptSettingsButtons(slot);
      observer.observe(slot, { childList: true, subtree: true });
    }
  }

  document.addEventListener("click", (event) => {
    const button = event.target.closest?.("[data-android-settings], [data-copy='invite']");
    if (!button) return;
    event.preventDefault();
    event.stopImmediatePropagation();
    const kind = button.dataset.androidSettings ? "menu" : "copy";
    if (kind === "menu") document.querySelector("dialog[open]")?.close();
    if (window.MonopolyOdishaApp) {
      window.MonopolyOdishaApp.postMessage(kind);
    } else {
      window.location.assign("/__android/" + kind);
    }
  }, true);

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", mount, { once: true });
  } else {
    mount();
  }
})();
