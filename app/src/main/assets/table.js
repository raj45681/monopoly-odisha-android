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
        --paper: #f5efe3; --surface: #fffbf2; --ink: #1b2330;
        --line: #d7cbb8; --blue-tint: #efe4d4;
      }
      :root[data-theme="dark"] {
        --paper: #121a26; --surface: #192531; --line: #3c4a57;
      }
      :root[data-theme] .site-header { background: var(--surface); }
      :root[data-theme] .invite-ticket .btn-primary,
      :root[data-theme] .lobby-start .btn-primary {
        background: #ebbd78; border-color: #c99453; color: #1b2330;
      }
      .invite-ticket .room-code { letter-spacing: .065em; }
      .lobby-copy h1 { font-family: Georgia, serif; letter-spacing: -.035em; }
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
