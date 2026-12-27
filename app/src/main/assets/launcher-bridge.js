(function () {
  "use strict";

  const LauncherBridge = {
    esAndroid() {
      return !!(window.AndroidLauncher &&
        typeof window.AndroidLauncher.listarJuegos === "function");
    },

    obtenerJuegos() {
      if (!this.esAndroid()) return [];
      try {
        const raw = window.AndroidLauncher.listarJuegos();
        const parsed = JSON.parse(raw || "[]");
        return Array.isArray(parsed) ? parsed : [];
      } catch (error) {
        console.error("ConsolaHub: no se pudo leer la biblioteca.", error);
        return [];
      }
    },

    abrirJuego(id) {
      if (!id || !this.esAndroid() ||
          typeof window.AndroidLauncher.abrirJuego !== "function") return false;
      try {
        window.AndroidLauncher.abrirJuego(String(id));
        return true;
      } catch (error) {
        console.error("ConsolaHub: no se pudo abrir la aplicación.", error);
        return false;
      }
    }
  };

  window.LauncherBridge = LauncherBridge;
})();
