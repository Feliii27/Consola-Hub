(function () {
  "use strict";

  const $ = (id) => document.getElementById(id);
  const profileScreen = $("profile-screen");
  const homeScreen = $("home-screen");
  const enterButton = $("enter-button");
  const appGrid = $("app-grid");
  const appCount = $("app-count");
  const libraryCount = $("library-count");
  let focusIndex = 0;
  let controls = [];
  let gamepadWasPressed = {};

  function enterHome() {
    if (!profileScreen || !homeScreen || homeScreen.classList.contains("hidden") === false) return;
    profileScreen.classList.add("hidden");
    homeScreen.classList.remove("hidden");
    loadApps();
    refreshControls();
    if (controls[0]) controls[0].focus();
  }

  function refreshControls() {
    controls = Array.from(document.querySelectorAll("#app-grid button, #downloads-button"));
    if (focusIndex >= controls.length) focusIndex = 0;
  }

  function makeAppCard(app, index) {
    const button = document.createElement("button");
    button.type = "button";
    button.className = "app-card";
    button.dataset.package = app.id || "";
    button.dataset.index = String(index);
    button.setAttribute("aria-label", "Abrir " + (app.nombre || "aplicación"));

    if (app.icono) {
      const icon = document.createElement("img");
      icon.className = "app-icon";
      icon.alt = "";
      icon.src = app.icono;
      icon.onerror = () => {
        icon.remove();
        const fallback = document.createElement("span");
        fallback.className = "app-icon-fallback";
        fallback.textContent = (app.nombre || "A").trim().charAt(0).toUpperCase();
        button.insertBefore(fallback, button.firstChild);
      };
      button.appendChild(icon);
    } else {
      const fallback = document.createElement("span");
      fallback.className = "app-icon-fallback";
      fallback.textContent = (app.nombre || "A").trim().charAt(0).toUpperCase();
      button.appendChild(fallback);
    }

    const name = document.createElement("span");
    name.className = "app-name";
    name.textContent = app.nombre || "Aplicación";
    button.appendChild(name);

    button.addEventListener("click", () => {
      if (window.LauncherBridge) window.LauncherBridge.abrirJuego(app.id);
    });
    button.addEventListener("focus", () => {
      focusIndex = controls.indexOf(button);
    });
    return button;
  }

  function loadApps() {
    appGrid.replaceChildren();
    const apps = window.LauncherBridge ? window.LauncherBridge.obtenerJuegos() : [];
    apps.sort((a, b) => (a.nombre || "").localeCompare(b.nombre || "", "es"));
    if (!apps.length) {
      const empty = document.createElement("div");
      empty.className = "empty-card";
      empty.textContent = "No se encontraron aplicaciones. Esta biblioteca se completa desde Android cuando instalás aplicaciones compatibles.";
      appGrid.appendChild(empty);
      appCount.textContent = "0 aplicaciones";
      libraryCount.textContent = "BIBLIOTECA VACÍA";
    } else {
      apps.forEach((app, index) => appGrid.appendChild(makeAppCard(app, index)));
      appCount.textContent = apps.length + (apps.length === 1 ? " aplicación" : " aplicaciones");
      libraryCount.textContent = apps.length + " ELEMENTOS";
    }
    refreshControls();
  }

  function moveFocus(delta) {
    refreshControls();
    if (!controls.length) return;
    focusIndex = (focusIndex + delta + controls.length) % controls.length;
    controls[focusIndex].focus();
    controls[focusIndex].scrollIntoView({ block: "nearest", inline: "nearest" });
  }

  function activateFocused() {
    refreshControls();
    if (controls[focusIndex]) controls[focusIndex].click();
  }

  function updateClock() {
    const now = new Date();
    const el = $("clock");
    if (el) el.textContent = now.toLocaleTimeString("es-AR", { hour: "2-digit", minute: "2-digit" });
  }

  function pollGamepad() {
    const pads = navigator.getGamepads ? navigator.getGamepads() : [];
    const pad = Array.from(pads).find(Boolean);
    if (pad) {
      const pressed = (index) => !!(pad.buttons[index] && pad.buttons[index].pressed);
      const edge = (key, value, action) => {
        if (value && !gamepadWasPressed[key]) action();
        gamepadWasPressed[key] = value;
      };

      const onProfile = !profileScreen.classList.contains("hidden");
      if (onProfile) {
        edge("confirm", pressed(0), enterHome);
      } else {
        edge("left", pressed(14) || (pad.axes[0] || 0) < -0.65, () => moveFocus(-1));
        edge("right", pressed(15) || (pad.axes[0] || 0) > 0.65, () => moveFocus(1));
        edge("confirm", pressed(0), activateFocused);
        edge("back", pressed(1), () => {
          homeScreen.classList.add("hidden");
          profileScreen.classList.remove("hidden");
        });
      }
    }
    window.requestAnimationFrame(pollGamepad);
  }

  if (enterButton) enterButton.addEventListener("click", enterHome);
  if ($("downloads-button")) {
    $("downloads-button").addEventListener("click", () => {
      window.location.href = "descargas.html";
    });
  }

  document.addEventListener("keydown", (event) => {
    if (!profileScreen.classList.contains("hidden")) {
      if (event.code === "Enter" || event.code === "Space" || event.code === "NumpadEnter") {
        event.preventDefault();
        enterHome();
      }
      return;
    }
    if (event.code === "ArrowRight" || event.code === "ArrowDown") {
      event.preventDefault(); moveFocus(1);
    } else if (event.code === "ArrowLeft" || event.code === "ArrowUp") {
      event.preventDefault(); moveFocus(-1);
    } else if (event.code === "Enter" || event.code === "Space") {
      event.preventDefault(); activateFocused();
    } else if (event.code === "Escape" || event.code === "Backspace") {
      homeScreen.classList.add("hidden");
      profileScreen.classList.remove("hidden");
    }
  });

  updateClock();
  window.setInterval(updateClock, 15000);
  if (window.requestAnimationFrame) window.requestAnimationFrame(pollGamepad);
})();
