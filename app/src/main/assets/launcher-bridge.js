(function () {
  "use strict";
  const native = window.AndroidLauncher;
  const excluded = ["com.google.android.", "com.android.", "com.motorola.", "com.tulauncher.consola"];
  const categories = new Set(["juegos", "musica", "entretenimiento"]);
  const mediaAllowlist = new Set(["com.google.android.youtube", "com.google.android.apps.youtube.music", "com.spotify.music", "com.netflix.mediaclient", "com.amazon.avod.thirdpartyclient", "com.disney.disneyplus", "com.wbd.stream", "com.hbo.hbonow"]);
  function filterApps(items) {
    const found = new Map();
    (Array.isArray(items) ? items : []).forEach(item => {
      if (!item || typeof item.id !== "string" || !item.id || item.id.startsWith("com.tulauncher.consola") || (!mediaAllowlist.has(item.id) && excluded.some(prefix => item.id.startsWith(prefix)))) return;
      if (typeof item.nombre !== "string" || !item.nombre.trim() || !categories.has(item.categoria)) return;
      if (!found.has(item.id)) found.set(item.id, { id: item.id, nombre: item.nombre.trim(), icono: typeof item.icono === "string" ? item.icono : "", categoria: item.categoria });
    });
    return Array.from(found.values()).sort((a, b) => a.nombre.localeCompare(b.nombre, "es"));
  }
  const api = {
    isAndroid: !!native, filterApps,
    getProfiles() { if (!native) return [{ id: "default", name: "Jugador 1", pinSalt: "", pinHash: "", avatar: "", wallpaper: "" }]; try { return JSON.parse(native.getProfiles() || "[]"); } catch (_) { return []; } },
    getActiveProfile() { try { return native ? native.getActiveProfile() : "default"; } catch (_) { return "default"; } },
    setActiveProfile(id) { try { return !!native && native.setActiveProfile(String(id)); } catch (_) { return false; } },
    saveProfiles(items) { try { return !!native && native.saveProfiles(JSON.stringify(items)); } catch (_) { return false; } },
    newPinSalt() { try { return native ? native.newPinSalt() : ""; } catch (_) { return ""; } },
    hashPin(pin, salt) { try { return native ? native.hashPin(String(pin), String(salt)) : ""; } catch (_) { return ""; } },
    verifyPin(pin, salt, hash) { try { return !!native && native.verifyPin(String(pin), String(salt), String(hash)); } catch (_) { return false; } },
    refreshApps() { if (!native) { window.onNativeApps && window.onNativeApps([]); return; } try { native.refreshApps(); } catch (error) { console.error("P54: no se pudo actualizar la biblioteca", error); } },
    enableMediaPlayback() { try { if (native) native.enableMediaPlayback(); } catch (_) {} },
    openApp(id) { try { return !!native && native.openApp(String(id)); } catch (_) { return false; } },
    pickImage(target) { try { return !!native && native.pickImage(String(target)); } catch (_) { return false; } },
    getConnectivity() { try { return native ? JSON.parse(native.getConnectivity()) : { wifi: "no disponible", bluetooth: "no disponible" }; } catch (_) { return { wifi: "desconocido", bluetooth: "desconocido" }; } },
    openSystemSettings(section) { try { return !!native && native.openSystemSettings(String(section)); } catch (_) { return false; } },
    getDeviceInfo() { try { return native ? JSON.parse(native.getDeviceInfo()) : {}; } catch (_) { return {}; } },
    getBatteryInfo() { try { return native ? JSON.parse(native.getBatteryInfo()) : {}; } catch (_) { return {}; } },
    openAppDetails(id) { try { return !!native && native.openAppDetails(String(id)); } catch (_) { return false; } },
    openStore(category) { try { return !!native && native.openStore(String(category)); } catch (_) { return false; } },
    shareLocal(text) { try { return !!native && native.shareLocal(String(text)); } catch (_) { return false; } },
    requestExit() { try { if (native) native.requestExit(); } catch (_) {} }
  };
  window.LauncherBridge = api;
})();

