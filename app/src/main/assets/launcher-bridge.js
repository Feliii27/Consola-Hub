const LauncherBridge = {
  esAndroid() {
    return Boolean(
      window.AndroidLauncher &&
      typeof window.AndroidLauncher.listarJuegos === "function"
    );
  },

  obtenerJuegos() {
    if (this.esAndroid()) {
      try {
        const crudo = window.AndroidLauncher.listarJuegos();
        const lista = JSON.parse(crudo);
        return Array.isArray(lista) ? lista : [];
      } catch (error) {
        console.error("Error leyendo juegos:", error);
        return [];
      }
    }

    return [
      { id: "demo-1", nombre: "Juego de prueba 1", icono: "" },
      { id: "demo-2", nombre: "Juego de prueba 2", icono: "" }
    ];
  },

  abrirJuego(id) {
    if (!id) return false;

    if (
      this.esAndroid() &&
      typeof window.AndroidLauncher.abrirJuego === "function"
    ) {
      window.AndroidLauncher.abrirJuego(String(id));
      return true;
    }

    console.log("En navegador abriría el ID:", id);
    return false;
  }
};

window.LauncherBridge = LauncherBridge;

(function crearMandoTactil() {
  function dispararTecla(tipo, key, code, keyCode) {
    const evento = new KeyboardEvent(tipo, {
      key,
      code,
      keyCode,
      which: keyCode,
      bubbles: true,
      cancelable: true
    });

    document.dispatchEvent(evento);
    window.dispatchEvent(evento);
  }

  function montar() {
    if (document.getElementById("mando-tactil-overlay")) return;

    const estilo = document.createElement("style");

    estilo.textContent = `
      #mando-tactil-overlay {
        position: fixed;
        inset: 0;
        z-index: 99999;
        pointer-events: none;
        user-select: none;
        -webkit-user-select: none;
        touch-action: none;
        font-family: sans-serif;
      }

      .mt-btn {
        position: fixed;
        pointer-events: auto;
        border: 1.5px solid rgba(255,255,255,0.45);
        background: rgba(15,20,30,0.48);
        color: #fff;
        font-weight: 700;
        display: flex;
        align-items: center;
        justify-content: center;
        backdrop-filter: blur(4px);
      }

      .mt-btn:active, .mt-btn.activo {
        background: rgba(255,255,255,0.32);
        transform: scale(0.94);
      }

      .mt-hombro {
        width: 58px;
        height: 30px;
        border-radius: 10px;
        font-size: 12px;
      }

      .mt-dpad {
        width: 48px;
        height: 48px;
        border-radius: 12px;
        font-size: 18px;
      }

      .mt-accion {
        width: 48px;
        height: 48px;
        border-radius: 50%;
        font-size: 18px;
      }

      .mt-centro {
        width: 68px;
        height: 28px;
        border-radius: 14px;
        font-size: 10px;
        letter-spacing: 0.4px;
      }
    `;

    document.head.appendChild(estilo);

    const contenedor = document.createElement("div");
    contenedor.id = "mando-tactil-overlay";

    const botones = [
      { texto: "L2", css: "top:12px;left:14px;", cls: "mt-hombro", key: "q", code: "KeyQ", kc: 81 },
      { texto: "L1", css: "top:48px;left:14px;", cls: "mt-hombro", key: "e", code: "KeyE", kc: 69 },
      { texto: "R2", css: "top:12px;right:14px;", cls: "mt-hombro", key: "r", code: "KeyR", kc: 82 },
      { texto: "R1", css: "top:48px;right:14px;", cls: "mt-hombro", key: "f", code: "KeyF", kc: 70 },
      { texto: "SHARE", css: "top:16px;left:50%;transform:translateX(-115%);", cls: "mt-centro", key: "Tab", code: "Tab", kc: 9 },
      { texto: "OPT", css: "top:16px;left:50%;transform:translateX(15%);", cls: "mt-centro", key: "m", code: "KeyM", kc: 77 },
      { texto: "HOME", css: "bottom:14px;left:50%;transform:translateX(-50%);", cls: "mt-centro", key: "Home", code: "Home", kc: 36 },
      { texto: "▲", css: "bottom:118px;left:72px;", cls: "mt-dpad", key: "ArrowUp", code: "ArrowUp", kc: 38 },
      { texto: "▼", css: "bottom:18px;left:72px;", cls: "mt-dpad", key: "ArrowDown", code: "ArrowDown", kc: 40 },
      { texto: "◄", css: "bottom:68px;left:22px;", cls: "mt-dpad", key: "ArrowLeft", code: "ArrowLeft", kc: 37 },
      { texto: "►", css: "bottom:68px;left:122px;", cls: "mt-dpad", key: "ArrowRight", code: "ArrowRight", kc: 39 },
      { texto: "△", css: "bottom:118px;right:72px;", cls: "mt-accion", key: "i", code: "KeyI", kc: 73 },
      { texto: "✕", css: "bottom:18px;right:72px;", cls: "mt-accion", key: "Enter", code: "Enter", kc: 13 },
      { texto: "□", css: "bottom:68px;right:122px;", cls: "mt-accion", key: "u", code: "KeyU", kc: 85 },
      { texto: "○", css: "bottom:68px;right:22px;", cls: "mt-accion", key: "Escape", code: "Escape", kc: 27 }
    ];

    botones.forEach((b) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = `mt-btn ${b.cls}`;
      btn.style.cssText = b.css;
      btn.textContent = b.texto;

      const presionar = (e) => {
        e.preventDefault();
        btn.classList.add("activo");
        dispararTecla("keydown", b.key, b.code, b.kc);
      };

      const soltar = (e) => {
        e.preventDefault();
        btn.classList.remove("activo");
        dispararTecla("keyup", b.key, b.code, b.kc);
      };

      btn.addEventListener("pointerdown", presionar);
      btn.addEventListener("pointerup", soltar);
      btn.addEventListener("pointercancel", soltar);
      btn.addEventListener("pointerleave", soltar);

      contenedor.appendChild(btn);
    });

    document.body.appendChild(contenedor);
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", montar);
  } else {
    montar();
  }
})();
