(function () {
  "use strict";
  const native = window.AndroidLauncher;
  const api = {
    isAndroid: !!native,
    getProfiles() {
      if (!native) return [{ id: "default", name: "Jugador 1", pinSalt: "", pinHash: "", avatar: "", wallpaper: "" }];
      try { return JSON.parse(native.getProfiles() || "[]"); } catch (_) { return []; }
    },
    getActiveProfile() { try { return native ? native.getActiveProfile() : "default"; } catch (_) { return "default"; } },
    setActiveProfile(id) { try { return !!native && native.setActiveProfile(String(id)); } catch (_) { return false; } },
    saveProfiles(items) { try { return !!native && native.saveProfiles(JSON.stringify(items)); } catch (_) { return false; } },
    newPinSalt() { try { return native ? native.newPinSalt() : ""; } catch (_) { return ""; } },
    hashPin(pin, salt) { try { return native ? native.hashPin(String(pin), String(salt)) : ""; } catch (_) { return ""; } },
    verifyPin(pin, salt, hash) { try { return !!native && native.verifyPin(String(pin), String(salt), String(hash)); } catch (_) { return false; } },
    refreshApps() {
      if (!native) { window.onNativeApps && window.onNativeApps([]); return; }
      try { native.refreshApps(); } catch (error) { console.error("ConsolaHub: no se pudo actualizar la biblioteca", error); }
    },
    openApp(id) { try { return !!native && native.openApp(String(id)); } catch (_) { return false; } },
    pickImage(target) { try { return !!native && native.pickImage(String(target)); } catch (_) { return false; } },
    getConnectivity() { try { return native ? JSON.parse(native.getConnectivity()) : { wifi: "no disponible", bluetooth: "no disponible" }; } catch (_) { return { wifi: "desconocido", bluetooth: "desconocido" }; } },
    openSystemSettings(section) { try { return !!native && native.openSystemSettings(String(section)); } catch (_) { return false; } },
    getDeviceInfo() { try { return native ? JSON.parse(native.getDeviceInfo()) : {}; } catch (_) { return {}; } },
    shareLocal(text) { try { return !!native && native.shareLocal(String(text)); } catch (_) { return false; } }
  };
  window.LauncherBridge = api;
})();