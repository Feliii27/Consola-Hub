(function(){
"use strict";
const methods=new Set(["refreshApps","openApp","getProfiles","getActiveProfile","setActiveProfile","saveProfiles","newPinSalt","hashPin","verifyPin","pickImage","enableMediaPlayback","getConnectivity","openSystemSettings","getDeviceInfo","getBatteryInfo","openAppDetails","openStore","requestExit","shareLocal"]);
const pending=new Map(), delays=[0,120,400,1200];
function nativeNow(){try{return window.AndroidLauncher||null}catch(_){return null}}
function safeNativeCall(method,args,validate,fallback){
  if(!methods.has(method)||!Array.isArray(args)||typeof validate!=="function"||!validate(args))return fallback;
  const invoke=()=>{const n=nativeNow();if(!n||typeof n[method]!=="function")return {ok:false};try{return {ok:true,value:n[method].apply(n,args)}}catch(error){return {ok:false,error}}};
  const first=invoke();if(first.ok)return first.value;
  if(!pending.has(method)){pending.set(method,true);delays.slice(1).forEach(delay=>setTimeout(()=>{if(!pending.has(method))return;const result=invoke();if(result.ok){pending.delete(method);try{window.dispatchEvent(new CustomEvent("p54:native-ready",{detail:{method,value:result.value}}))}catch(_){}}},delay))}
  return fallback;
}
const str=a=>a.every(v=>typeof v==="string"), oneString=a=>a.length===1&&str(a), twoStrings=a=>a.length===2&&str(a), threeStrings=a=>a.length===3&&str(a), noArgs=a=>a.length===0;
const mediaAllowlist=new Set(["com.google.android.youtube","com.google.android.apps.youtube.music","com.spotify.music","com.netflix.mediaclient","com.amazon.avod.thirdpartyclient","com.disney.disneyplus","com.wbd.stream","com.hbo.hbonow"]);
const excluded=["com.google.android.","com.android.","com.motorola.","com.tulauncher.consola"],categories=new Set(["juegos","musica","entretenimiento"]);
function filterApps(items){if(!Array.isArray(items))return[];const found=new Map();for(const item of items){if(!item||typeof item!=="object"||typeof item.id!=="string"||!item.id)continue;if(item.id.startsWith("com.tulauncher.consola")||(!mediaAllowlist.has(item.id)&&excluded.some(p=>item.id.startsWith(p))))continue;if(typeof item.nombre!=="string"||!item.nombre.trim()||!categories.has(item.categoria))continue;if(!found.has(item.id))found.set(item.id,{id:item.id,nombre:item.nombre.trim(),icono:typeof item.icono==="string"?item.icono:"",categoria:item.categoria})}return Array.from(found.values()).sort((a,b)=>a.nombre.localeCompare(b.nombre,"es"))}
function json(method,fallback,validate){const value=safeNativeCall(method,[],noArgs,"");if(typeof value!=="string")return fallback;try{const parsed=JSON.parse(value);return validate(parsed)?parsed:fallback}catch(_){return fallback}}
window.safeNativeCall=safeNativeCall;
window.LauncherBridge={
 isAndroid:!!nativeNow(),filterApps,
 getProfiles(){const x=json("getProfiles",[],Array.isArray);return x.length?x:[{id:"default",name:"Jugador 1",pinSalt:"",pinHash:"",avatar:"",wallpaper:""}]},
 getActiveProfile(){const x=safeNativeCall("getActiveProfile",[],noArgs,"default");return typeof x==="string"?x:"default"},
 setActiveProfile(id){return safeNativeCall("setActiveProfile",[String(id)],oneString,false)===true},
 saveProfiles(items){return Array.isArray(items)&&safeNativeCall("saveProfiles",[JSON.stringify(items)],oneString,false)===true},
 newPinSalt(){const x=safeNativeCall("newPinSalt",[],noArgs,"");return typeof x==="string"?x:""},
 hashPin(pin,salt){const x=safeNativeCall("hashPin",[String(pin),String(salt)],twoStrings,"");return typeof x==="string"?x:""},
 verifyPin(pin,salt,hash){return safeNativeCall("verifyPin",[String(pin),String(salt),String(hash)],threeStrings,false)===true},
 refreshApps(){safeNativeCall("refreshApps",[],noArgs,undefined);if(!nativeNow())window.onNativeApps&&window.onNativeApps([])},
 enableMediaPlayback(){safeNativeCall("enableMediaPlayback",[],noArgs,undefined)},
 openApp(id){return safeNativeCall("openApp",[String(id)],oneString,false)===true},
 pickImage(target){return target==="avatar"&&safeNativeCall("pickImage",[target],oneString,false)===true},
 getConnectivity(){return json("getConnectivity",{wifi:"no disponible",bluetooth:"no disponible"},x=>!!x&&typeof x==="object"&&typeof x.wifi==="string"&&typeof x.bluetooth==="string")},
 openSystemSettings(section){return safeNativeCall("openSystemSettings",[String(section)],oneString,false)===true},
 getDeviceInfo(){return json("getDeviceInfo",{},x=>!!x&&typeof x==="object")},
 getBatteryInfo(){return json("getBatteryInfo",{},x=>!!x&&typeof x==="object"&&(x.level===undefined||typeof x.level==="number"))},
 openAppDetails(id){return safeNativeCall("openAppDetails",[String(id)],oneString,false)===true},
 openStore(category){return safeNativeCall("openStore",[String(category)],oneString,false)===true},
 shareLocal(text){return safeNativeCall("shareLocal",[String(text)],oneString,false)===true},
 requestExit(){safeNativeCall("requestExit",[],noArgs,undefined)}
};
})();
