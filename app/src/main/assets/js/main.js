import * as THREE from 'three';
import { GLTFLoader } from './GLTFLoader.js';

const canvas=document.getElementById('scene');
const gunAudio=new Audio('./audio/minigun.mp3');gunAudio.loop=true;gunAudio.volume=.62;gunAudio.preload='auto';
const impactAudio=new Audio('./audio/explosion.mp3');impactAudio.volume=.72;impactAudio.preload='auto';
const jetAudio=new Audio('./audio/jet-flyby.mp3');jetAudio.volume=.25;jetAudio.preload='auto';
const rocketAudio=new Audio('./audio/rocket-launch.mp3');rocketAudio.volume=.48;rocketAudio.preload='auto';
const motorAudio=new Audio('./audio/motor.mp3');motorAudio.loop=true;motorAudio.volume=.20;motorAudio.preload='auto';
const radarAudio=new Audio('./audio/radar.mp3');radarAudio.volume=.42;radarAudio.preload='auto';
const ambientAudio=new Audio('./audio/ambient.mp3');ambientAudio.loop=true;ambientAudio.volume=.11;ambientAudio.preload='auto';
let audioUnlocked=false;
function enableAmbient(){audioUnlocked=true;if(ambientAudio.paused)ambientAudio.play().catch(()=>{});}
function playOneShot(base){const a=base.cloneNode();a.volume=base.volume;a.play().catch(()=>{});}

const renderer=new THREE.WebGLRenderer({canvas,antialias:false,powerPreference:'high-performance'});
renderer.setPixelRatio(Math.min(window.devicePixelRatio||1,1.25));
renderer.setSize(innerWidth,innerHeight);
renderer.outputColorSpace=THREE.SRGBColorSpace;
renderer.toneMapping=THREE.ACESFilmicToneMapping;
renderer.toneMappingExposure=1.12;
renderer.shadowMap.enabled=false;
renderer.shadowMap.type=THREE.PCFSoftShadowMap;

const scene=new THREE.Scene();
scene.background=new THREE.Color(0x8297a0);
scene.fog=new THREE.Fog(0x8297a0,42,115);
const camera=new THREE.PerspectiveCamera(54,innerWidth/innerHeight,.1,180);
camera.position.set(0,3.2,8.3);
camera.lookAt(0,1.2,-14);
const hemi=new THREE.HemisphereLight(0xc8d9e2,0x353d32,1.55);scene.add(hemi);
const sun=new THREE.DirectionalLight(0xffe4c4,2.3);sun.position.set(-15,24,8);sun.castShadow=true;sun.shadow.mapSize.set(1024,1024);sun.shadow.camera.left=-35;sun.shadow.camera.right=35;sun.shadow.camera.top=35;sun.shadow.camera.bottom=-35;scene.add(sun);
const fill=new THREE.DirectionalLight(0x8ba7c1,.65);fill.position.set(15,9,-20);scene.add(fill);

function makeArmorTexture(){
 const c=document.createElement('canvas');c.width=256;c.height=256;const ctx=c.getContext('2d');
 ctx.fillStyle='#465044';ctx.fillRect(0,0,256,256);
 const palette=['#303a31','#59634d','#6a7055','#3c473b','#73745c','#252e29'];
 for(let i=0;i<420;i++){
   ctx.fillStyle=palette[Math.floor(Math.random()*palette.length)];
   const x=Math.random()*256,y=Math.random()*256,w=4+Math.random()*28,h=3+Math.random()*20;
   ctx.save();ctx.translate(x,y);ctx.rotate((Math.random()-.5)*.8);ctx.fillRect(0,0,w,h);ctx.restore();
 }
 for(let i=0;i<1100;i++){ctx.fillStyle=Math.random()>.5?'#1d261f55':'#a3a58a44';ctx.fillRect(Math.random()*256,Math.random()*256,1+Math.random()*2,1);}
 const tex=new THREE.CanvasTexture(c);tex.wrapS=tex.wrapT=THREE.RepeatWrapping;tex.repeat.set(1.4,1.4);tex.colorSpace=THREE.SRGBColorSpace;return tex;
}
const mat=(color,roughness=.72,metalness=.12)=>new THREE.MeshStandardMaterial({color,roughness,metalness});
const armorTexture=makeArmorTexture();
const mats={
 armor:new THREE.MeshStandardMaterial({map:armorTexture,roughness:.88,metalness:.22}),dark:mat(0x202b2a,.5,.65),edge:mat(0x7b8578,.38,.65),
 glass: new THREE.MeshStandardMaterial({color:0x182f39,metalness:.6,roughness:.18}),
 rubber:mat(0x111615,.94,.02),sand:mat(0x8b7654,1,0),green:mat(0x384536,1,0),
 steel:mat(0x747d80,.42,.72),yellow:mat(0xc29a3c,.72,.18)
};
const world=new THREE.Group();scene.add(world);
const weaponRoot=new THREE.Group();scene.add(weaponRoot);
let weaponYaw=new THREE.Group();weaponRoot.add(weaponYaw);
let weaponPitch=new THREE.Group();weaponYaw.add(weaponPitch);
let barrelCluster=new THREE.Group();weaponPitch.add(barrelCluster);
let weaponIndex=0,environmentIndex=0,freeMode=false,paused=false,tracking=false,firing=false,cameraMode=0;
const SAVE_KEY='globalAirDefense.v1';
let saved={};try{saved=JSON.parse(localStorage.getItem(SAVE_KEY)||'{}');}catch(e){saved={};}
let credits=Number(saved.credits||0),ammoUpgrade=Number(saved.ammoUpgrade||0),aimUpgrade=Number(saved.aimUpgrade||0),rateUpgrade=Number(saved.rateUpgrade||0);
let baseIntegrity=100,ammo=Math.round(450*(1+ammoUpgrade*.12)),kills=0,diverted=0,shots=0,wave=1,waveSpawnsLeft=3,spawnClock=1.8,fireClock=0,spin=0,toastClock=0;
function persist(){try{localStorage.setItem(SAVE_KEY,JSON.stringify({credits,ammoUpgrade,aimUpgrade,rateUpgrade}));}catch(e){}}
function refreshShop(){
 document.getElementById('shopCredits').textContent='CREDITS '+credits+'  •  AMMO LV '+ammoUpgrade+'  •  AIM LV '+aimUpgrade+'  •  RATE LV '+rateUpgrade;
 document.getElementById('buyAmmo').textContent='BUY · '+(180+ammoUpgrade*120);
 document.getElementById('buyAim').textContent='BUY · '+(240+aimUpgrade*160);
 document.getElementById('buyRate').textContent='BUY · '+(300+rateUpgrade*200);
}
const targets=[],tracers=[],explosions=[],decoyEffects=[];
const templates={};window.__GAD_MODELS=[];window.__GAD_MODEL_ERRORS=[];let completedModels=0;
const loader=new GLTFLoader();
const modelPaths={fighter:'./models/modern-fighter-jet.glb',drone:'./models/military-surveillance-drone.glb',heli:'./models/attack-helicopter.glb',bomber:'./models/stealth-bomber-flying-wing.glb',carrier:'./models/aircraft-carrier.glb',barracks:'./models/military-barracks-building.glb',armyBase:'./models/army-base.glb',utility4x4:'./models/military-utility-4x4.glb',apc:'./models/armored-personnel-carrier.glb'};
for(const [key,path] of Object.entries(modelPaths)){
 loader.load(path,g=>{templates[key]=g.scene;window.__GAD_MODELS.push(key);if(['carrier','barracks','armyBase','utility4x4','apc'].includes(key))buildEnvironment(environmentIndex);completedModels++;if(completedModels===Object.keys(modelPaths).length&&window.GADBridge&&typeof window.GADBridge.onAssetsReady==='function')window.GADBridge.onAssetsReady(window.__GAD_MODELS.length);},undefined,()=>{templates[key]=null;window.__GAD_MODEL_ERRORS.push(key);completedModels++;if(completedModels===Object.keys(modelPaths).length&&window.GADBridge&&typeof window.GADBridge.onAssetsReady==='function')window.GADBridge.onAssetsReady(window.__GAD_MODELS.length);});
}

function box(parent,w,h,d,material,x=0,y=0,z=0){
 const mesh=new THREE.Mesh(new THREE.BoxGeometry(w,h,d),material);mesh.position.set(x,y,z);mesh.castShadow=true;mesh.receiveShadow=true;parent.add(mesh);return mesh;
}
function cylinder(parent,rt,rb,len,material,x=0,y=0,z=0,rotX=0){
 const mesh=new THREE.Mesh(new THREE.CylinderGeometry(rt,rb,len,20),material);mesh.position.set(x,y,z);mesh.rotation.x=rotX;mesh.castShadow=true;mesh.receiveShadow=true;parent.add(mesh);return mesh;
}
function sphere(parent,r,material,x=0,y=0,z=0){
 const m=new THREE.Mesh(new THREE.SphereGeometry(r,18,12),material);m.position.set(x,y,z);m.castShadow=true;parent.add(m);return m;
}
function clearGroup(group){while(group.children.length)group.remove(group.children[0]);}
function showToast(text){const el=document.getElementById('toast');el.textContent=text;el.style.opacity='1';toastClock=1.35;}

function buildWeapon(){
 clearGroup(weaponRoot);weaponYaw=new THREE.Group();weaponRoot.add(weaponYaw);weaponPitch=new THREE.Group();weaponYaw.add(weaponPitch);barrelCluster=new THREE.Group();weaponPitch.add(barrelCluster);
 cylinder(weaponRoot,1.05,1.28,.42,mats.dark,0,.25,1.4);
 cylinder(weaponRoot,.92,1.0,.32,mats.armor,0,.55,1.4);
 cylinder(weaponRoot,.68,.82,.18,mats.edge,0,.79,1.4);
 box(weaponRoot,2.0,.26,1.9,mats.armor,0,.93,1.4);
 box(weaponRoot,1.72,.14,1.55,mats.dark,0,1.13,1.36);
 if(weaponIndex===0){
   // Centurion-style mobile C-RAM carrier: heavy 8x8 chassis and forward cab.
   box(weaponRoot,2.42,.42,4.35,mats.dark,0,.22,1.42);
   box(weaponRoot,2.26,.16,3.95,mats.armor,0,.48,1.43);
   box(weaponRoot,2.04,.78,1.18,mats.armor,0,.88,-.20);
   box(weaponRoot,1.78,.48,.12,mats.glass,0,1.12,-.83);
   box(weaponRoot,2.08,.13,.68,mats.edge,0,1.31,-.24);
   for(const side of [-1,1])for(const z of [.10,1.08,2.05,2.98]){
     const wheel=cylinder(weaponRoot,.40,.40,.24,mats.rubber,side*1.19,.43,z,0);
     wheel.rotation.z=Math.PI/2;
     cylinder(weaponRoot,.22,.22,.26,mats.steel,side*1.20,.43,z,0).rotation.z=Math.PI/2;
     box(weaponRoot,.08,.40,.48,mats.dark,side*1.25,.44,z);
   }
   box(weaponRoot,.16,.18,3.75,mats.edge,0,.76,1.45);
 }else if(weaponIndex===1){
   // Phalanx shipboard pedestal and prominent radar radome.
   cylinder(weaponRoot,.92,1.08,.34,mats.dark,0,.28,1.4);
   cylinder(weaponRoot,.82,.92,.22,mats.edge,0,.53,1.4);
 }
 // angular armored receiver and side plates
 box(weaponPitch,1.72,.62,1.2,mats.armor,0,.05,.10);
 box(weaponPitch,1.35,.18,.78,mats.edge,0,.40,.25);
 box(weaponPitch,.24,.55,.95,mats.dark,-.78,.04,-.20);
 box(weaponPitch,.24,.55,.95,mats.dark,.78,.04,-.20);
 // optical / radar sensor pod
 const sensor=sphere(weaponPitch,.27,mats.glass,0,.53,.30);sensor.scale.set(1.3,.72,.8);
 if(weaponIndex===1){
   const radome=sphere(weaponPitch,.56,mats.armor,0,.94,.22);radome.scale.set(1.0,.78,.92);
   sphere(weaponPitch,.16,mats.glass,0,1.13,-.12);
   cylinder(weaponPitch,.58,.58,.12,mats.dark,0,.55,.22);
 }else if(weaponIndex===0){
   box(weaponPitch,.38,.25,.62,mats.dark,0,.53,.35);
   sphere(weaponPitch,.18,mats.glass,0,.72,.36);
 }
 cylinder(weaponPitch,.19,.24,.24,mats.dark,0,.79,.28);
 // barrel assembly differs by system
 if(weaponIndex===3){
   // Outfit DLH / Siren-style naval offboard decoy canister rack
   for(let side of [-1,1]){
     box(weaponPitch,.72,.72,1.18,mats.dark,side*.52,.02,-.38);
     box(weaponPitch,.65,.62,1.05,mats.armor,side*.52,.04,-.38);
     for(let row=0;row<2;row++)for(let col=0;col<3;col++){
       const x=side*.52+(col-1)*.19,y=.14+row*.26;
       cylinder(weaponPitch,.105,.105,1.05,mats.steel,x,y,-.82,Math.PI/2);
       cylinder(weaponPitch,.12,.12,.10,mats.yellow,x,y,-1.36,Math.PI/2);
     }
   }
   const antenna=box(weaponPitch,.08,.85,.08,mats.edge,0,.68,.25);
   sphere(weaponPitch,.16,mats.glass,0,1.12,.25);
 }else if(weaponIndex===4){
   // Iron Dome launcher pods
   const podGroup=new THREE.Group();weaponPitch.add(podGroup);
   for(let side=-1;side<=1;side+=2){
     box(podGroup,.58,.78,1.1,mats.dark,side*.83,.03,-.1);
     box(podGroup,.52,.67,.92,mats.armor,side*.83,.06,-.12);
     for(let row=0;row<2;row++)for(let col=0;col<2;col++){
       cylinder(podGroup,.09,.09,.12,mats.rubber,side*.83+(col-.5)*.20,.16+(row-.5)*.22,-.68,Math.PI/2);
     }
   }
 }else{
   const count=weaponIndex===2?11:6;
   for(let i=0;i<count;i++){
     const a=i*2*Math.PI/count;
     const radius=count===11?.39:.31;
     const b=cylinder(barrelCluster,.066,.075,2.65,mats.steel,Math.cos(a)*radius,Math.sin(a)*radius,-1.42,Math.PI/2);
     const muzzle=cylinder(barrelCluster,.083,.083,.18,mats.dark,Math.cos(a)*radius,Math.sin(a)*radius,-2.78,Math.PI/2);
   }
   cylinder(weaponPitch,.54,.54,.20,mats.dark,0,0,-1.38,Math.PI/2);
   cylinder(weaponPitch,.62,.62,.18,mats.edge,0,0,-.55,Math.PI/2);
 }
 // bolts, hinges, warning paint and small mechanical details
 for(let side of [-1,1]){
   for(let i=0;i<4;i++)sphere(weaponPitch,.035,mats.yellow,side*.88,-.18+i*.12,.35-i*.24);
   box(weaponPitch,.12,.08,.56,mats.yellow,side*.91,.36,-.28);
 }
 weaponRoot.position.set(0,0,1.45);
}
buildWeapon();

function makeTerrainTexture(base,accent){
 const c=document.createElement('canvas');c.width=256;c.height=256;const ctx=c.getContext('2d');
 ctx.fillStyle=base;ctx.fillRect(0,0,256,256);
 for(let i=0;i<900;i++){ctx.fillStyle=accent+(Math.floor(Math.random()*35)+12).toString(16).padStart(2,'0');const x=Math.random()*256,y=Math.random()*256,s=1+Math.random()*8;ctx.fillRect(x,y,s,s*.65);}
 const tex=new THREE.CanvasTexture(c);tex.wrapS=tex.wrapT=THREE.RepeatWrapping;tex.repeat.set(8,10);tex.colorSpace=THREE.SRGBColorSpace;return tex;
}
const terrainMats=[
 new THREE.MeshStandardMaterial({map:makeTerrainTexture('#555c4c','#6e765e'),roughness:1}),
 new THREE.MeshStandardMaterial({map:makeTerrainTexture('#202a31','#46525b'),roughness:1}),
 new THREE.MeshStandardMaterial({color:0x254b5c,roughness:.34,metalness:.15}),
 new THREE.MeshStandardMaterial({map:makeTerrainTexture('#55594e','#78806c'),roughness:1}),
 new THREE.MeshStandardMaterial({map:makeTerrainTexture('#987b52','#b89b6c'),roughness:1})
];
function buildEnvironment(index){
 clearGroup(world);
 const ground=new THREE.Mesh(new THREE.PlaneGeometry(180,180,1,1),terrainMats[index]);ground.rotation.x=-Math.PI/2;ground.position.set(0,-.12,-30);ground.receiveShadow=true;world.add(ground);
 if(index===2){
   if(templates.carrier){
     const ship=templates.carrier.clone(true);ship.scale.set(80,35,100);ship.position.set(0,.12,-36);ship.rotation.y=Math.PI;ship.traverse(o=>{if(o.isMesh){o.castShadow=true;o.receiveShadow=true;}});world.add(ship);
   }else{
     for(let i=0;i<7;i++){const deck=box(world,9,.6,24,mat(0x454b4c,.85,.2),(i-3)*9,.05,-28);deck.position.y=-.08;}
     box(world,5,1.2,22,mat(0x555d5c,.65,.35),0,.12,-28);
     for(let i=-2;i<=2;i++)box(world,.07,.025,15,mats.yellow,i*.75,.36,-28);
   }
 }else if(index===1){
   if(templates.barracks){
     for(let i=-1;i<=1;i++){const b=templates.barracks.clone(true);b.scale.setScalar(8);b.position.set(i*13,0,-34);b.traverse(o=>{if(o.isMesh){o.castShadow=true;o.receiveShadow=true;}});world.add(b);}
   }else for(let i=-3;i<=3;i++){
     const hangar=box(world,5,3.4,5,mat(0x38434a,.82,.3),i*8,1.55,-33);
     box(world,5.1,.18,5.2,mats.dark,i*8,3.32,-33);
     box(world,2.4,2.1,.12,mat(0x121c21,.6,.25),i*8,.95,-30.4);
     const lamp=sphere(world,.11, new THREE.MeshBasicMaterial({color:0xffc66b}),i*8+2.25,3.3,-29.9);
   }
   for(let i=-3;i<=3;i++)box(world,.10,.12,6,mats.yellow,i*5,.03,-9);
 }else if(index===3){
   for(let i=-5;i<=5;i++){
     const h=9+(i%3)*2;const geo=new THREE.ConeGeometry(5,h,5);const m=new THREE.Mesh(geo,mat(i%2?0x657164:0x515d57,1,0));m.position.set(i*8,h/2-1,-39-Math.abs(i%3)*4);m.castShadow=true;world.add(m);
   }
   box(world,5,.18,36,mat(0x44483e),0,-.01,-13);
 }else if(index===4){
   for(let i=-6;i<=6;i++){
     const dune=new THREE.Mesh(new THREE.SphereGeometry(1,18,10),mat(i%2?0x9b8057:0xb19262,1,0));dune.scale.set(7,1.2,5);dune.position.set(i*8,-.2,-30-(i%3)*5);world.add(dune);
   }
 }else{
   if(index===0&&templates.armyBase){
     const base=templates.armyBase.clone(true);base.scale.setScalar(7);base.position.set(0,0,-34);base.traverse(o=>{if(o.isMesh){o.castShadow=true;o.receiveShadow=true;}});world.add(base);
   }else for(let i=-3;i<=3;i++){
     box(world,5,2.8,4,mat(0x4a554e,.9,.1),i*8,1.25,-35);
     box(world,5.1,.18,4.2,mats.dark,i*8,2.72,-35);
   }
   for(let i=0;i<12;i++){
     const crate=box(world,.65,.65,.65,mat(0x554a36),-12+(i%6)*4,.32,-10-Math.floor(i/6)*4);
   }
 }
 if(index!==2&&templates.utility4x4&&(index===0||index===1||index===4)){
   const truck=templates.utility4x4.clone(true);truck.scale.setScalar(7.2);truck.position.set(index===4?-12:12,0,-24);truck.rotation.y=index===4?-.35:Math.PI-.35;truck.traverse(o=>{if(o.isMesh){o.castShadow=true;o.receiveShadow=true;}});world.add(truck);
 }
 if((index===0||index===3)&&templates.apc){
   const vehicle=templates.apc.clone(true);vehicle.scale.setScalar(7.5);vehicle.position.set(-13,0,-32);vehicle.rotation.y=.55;vehicle.traverse(o=>{if(o.isMesh){o.castShadow=true;o.receiveShadow=true;}});world.add(vehicle);
 }
 // far ridge / horizon structures
 const horizon=new THREE.Mesh(new THREE.BoxGeometry(160,1,1),mat(0x293438));horizon.position.set(0,0,-70);world.add(horizon);
}
buildEnvironment(0);

function targetFallback(kind){
 const g=new THREE.Group();const body=mat(0x78838a,.58,.35),dark=mat(0x323c42,.48,.5);
 if(kind==='missile'){
   cylinder(g,.12,.08,2.0,body,0,0,0,Math.PI/2);
   const nose=new THREE.Mesh(new THREE.ConeGeometry(.12,.48,12),dark);nose.rotation.x=-Math.PI/2;nose.position.z=-1.12;g.add(nose);
   for(let s of [-1,1])box(g,.42,.05,.22,dark,s*.18,0,.62);
 }else if(kind==='heli'){
   box(g,.5,.45,2.3,body);box(g,3.4,.09,.28,body,0,.08,0);box(g,.1,.12,3.8,dark,0,.12,0);cylinder(g,.04,.04,3.6,dark,0,.35,0);
 }else{
   box(g,.38,.34,2.9,body);box(g,3.4,.10,.72,body,0,0,-.05);box(g,.85,.12,.48,dark,0,.17,.9);box(g,.12,.6,.45,body,0,.35,1.05);
 }
 return g;
}
function addTarget(kind){
 if(kind==='fighter'||kind==='bomber')playOneShot(jetAudio);
 const source=templates[kind];
 let obj=source?source.clone(true):targetFallback(kind);
 obj.traverse(o=>{if(o.isMesh){o.castShadow=true;o.receiveShadow=true;}});
 obj.scale.setScalar(kind==='missile'?.78:kind==='drone'?3.8:kind==='heli'?6.0:kind==='bomber'?8.0:6.5);
 obj.rotation.y=Math.PI;
 const side=Math.random()<.5?-1:1;
 const x=side*(21+Math.random()*5),z=-20-Math.random()*26,y=7+Math.random()*7;
 obj.position.set(x,y,z);
 scene.add(obj);
 targets.push({obj,kind,x,y,z,side,hp:kind==='missile'?1:kind==='drone'?1:kind==='bomber'?5:3,alive:true,speed:kind==='missile'?8.5:kind==='drone'?4.6:kind==='heli'?2.4:3.4,phase:Math.random()*6});
}
function removeTarget(t){scene.remove(t.obj);t.alive=false;}
function chooseTarget(){let alive=targets.filter(t=>t.alive);if(weaponIndex===4)alive=alive.filter(t=>t.kind==='missile'||t.kind==='drone');if(!alive.length)return null;return alive.reduce((best,t)=>aimError(t)<aimError(best)?t:best,alive[0]);}
function aimAngles(t){const dx=t.x,dz=t.z-1.45,dy=t.y-1.1;return {yaw:Math.atan2(-dx,-dz),pitch:Math.atan2(dy,Math.hypot(dx,dz))};}
function aimError(t){const a=aimAngles(t);return Math.abs(a.yaw-weaponYaw.rotation.y)+Math.abs(a.pitch-weaponPitch.rotation.x);}
function addTracer(target){
 const start=new THREE.Vector3(0,1.15,-1.55).applyMatrix4(weaponPitch.matrixWorld);
 const end=target?target.obj.position.clone():new THREE.Vector3(Math.sin(weaponYaw.rotation.y)*20,5,-24);
 const geo=new THREE.BufferGeometry().setFromPoints([start,end]);
 const line=new THREE.Line(geo,new THREE.LineBasicMaterial({color:0xffd48a,transparent:true,opacity:.95}));
 scene.add(line);tracers.push({line,life:.12});
}
function explode(pos){
 playOneShot(impactAudio);
 const group=new THREE.Group();scene.add(group);group.position.copy(pos);
 const core=new THREE.Mesh(new THREE.SphereGeometry(.55,12,8),new THREE.MeshBasicMaterial({color:0xff8a32,transparent:true,opacity:.9}));group.add(core);
 const halo=new THREE.Mesh(new THREE.SphereGeometry(.95,12,8),new THREE.MeshBasicMaterial({color:0xffd17a,transparent:true,opacity:.25,wireframe:true}));group.add(halo);
 explosions.push({group,life:.7,max:.7});
}
function decoyPulse(pos){
 const ring=new THREE.Mesh(new THREE.TorusGeometry(.38,.045,8,28),new THREE.MeshBasicMaterial({color:0x6ce5d4,transparent:true,opacity:.9}));
 ring.position.copy(pos);ring.lookAt(camera.position);scene.add(ring);decoyEffects.push({ring,life:.85,max:.85});
}
function fireOnce(){
 if(weaponIndex===3){
   if(ammo<=0){showToast('DECOY CANISTERS EMPTY');return;}
   if(environmentIndex!==2){showToast('SIREN IS A NAVAL DECOY  •  SELECT OPEN SEA');return;}
   const incoming=targets.find(t=>t.alive&&t.kind==='missile');
   if(!incoming){showToast('SIREN  •  NO INCOMING MISSILE TRACK');return;}
   ammo--;shots++;const p=incoming.obj.position.clone();removeTarget(incoming);decoyPulse(p);playOneShot(radarAudio);diverted++;credits+=60;persist();refreshShop();showToast('SIREN DECOY  •  MISSILE DIVERTED');updateHud();return;
 }
 if(ammo<=0){showToast('AMMUNITION DEPLETED');firing=false;document.getElementById('fire').classList.remove('active');document.getElementById('fire').textContent='FIRE OFF';return;}
 ammo--;shots++;
 if(weaponIndex===4)playOneShot(rocketAudio);
 const target=chooseTarget();addTracer(target);
 if(target){
   const a=aimAngles(target);const err=Math.hypot(a.yaw-weaponYaw.rotation.y,a.pitch-weaponPitch.rotation.x);
   const tolerance=(weaponIndex===4?.11:.055)*(1+aimUpgrade*.16);
   if(err<tolerance&&Math.abs(target.z)<58){
     if(weaponIndex===4&&(target.kind==='missile'||target.kind==='drone'))target.hp=0;else target.hp--;
     if(target.hp<=0){const p=target.obj.position.clone();removeTarget(target);explode(p);kills++;credits+=60;persist();refreshShop();showToast('TARGET DESTROYED  +60 CREDITS');}
   }
 }
 updateHud();
}
function updateHud(){
 const count=targets.filter(t=>t.alive).length;
 document.getElementById('readout').innerHTML='WAVE '+wave+'<br>TRACKS '+count+' &nbsp; KILLS '+kills+'<br>DIVERTED '+diverted+' &nbsp; AMMO '+ammo+'<br>BASE '+baseIntegrity+'%';
 const b=document.getElementById('blip');const t=targets.find(x=>x.alive);if(t){b.style.opacity='1';b.style.left=(50+THREE.MathUtils.clamp(t.x/30*40,-40,40))+'%';b.style.top=(50+THREE.MathUtils.clamp(-t.z/70*40,-40,40))+'%';}else b.style.opacity='.22';
}

const weaponNames=['C-RAM CENTURION','PHALANX CIWS','TYPE 1130','SIREN / NAVAL DECOY','IRON DOME'];
function setWeapon(i){weaponIndex=i;ammo=Math.round([450,450,500,30,24][i]*(1+ammoUpgrade*.12));buildWeapon();document.getElementById('fire').textContent=i===3?'DEPLOY DECOY':i===4?'LAUNCH':'FIRE OFF';document.getElementById('fire').classList.remove('active');firing=false;gunAudio.pause();updateHud();showToast(weaponNames[i]+' READY');}
function setEnvironment(i){
 environmentIndex=i;
 const sky=[0x8297a0,0x101b2a,0x7896a4,0x9aa9ae,0xd6b78c][i];
 scene.background=new THREE.Color(sky);scene.fog=new THREE.Fog(sky,i===1?24:42,i===1?90:125);
 hemi.intensity=i===1?.36:1.55;sun.intensity=i===1?.22:2.3;buildEnvironment(i);showToast(['BATTLEFIELD','NIGHT BASE','OPEN SEA','MOUNTAIN BORDER','DESERT BASE'][i]);
}

document.getElementById('weapon').addEventListener('change',e=>setWeapon(e.target.selectedIndex));
document.getElementById('environment').addEventListener('change',e=>setEnvironment(e.target.selectedIndex));
document.getElementById('mode').addEventListener('change',e=>{freeMode=e.target.selectedIndex===1;wave=1;waveSpawnsLeft=3;baseIntegrity=100;targets.forEach(removeTarget);targets.length=0;spawnClock=.3;showToast(freeMode?'FREE SIMULATION':'MISSION MODE');});
document.getElementById('track').addEventListener('click',e=>{enableAmbient();tracking=!tracking;e.currentTarget.classList.toggle('active',tracking);e.currentTarget.textContent=tracking?'TRACKING':'AUTO TRACK';if(tracking)playOneShot(radarAudio);});
document.getElementById('fire').addEventListener('click',e=>{enableAmbient();firing=!firing;e.currentTarget.classList.toggle('active',firing);e.currentTarget.textContent=firing?(weaponIndex===3?'DECOY READY':weaponIndex===4?'LAUNCHING':'FIRE ON'):(weaponIndex===3?'DEPLOY DECOY':weaponIndex===4?'LAUNCH':'FIRE OFF');if(firing&&weaponIndex<3){gunAudio.currentTime=0;gunAudio.play().catch(()=>{});}else{gunAudio.pause();gunAudio.currentTime=0;}});
document.getElementById('pause').addEventListener('click',e=>{paused=!paused;e.currentTarget.textContent=paused?'RESUME':'PAUSE';if(paused){gunAudio.pause();ambientAudio.pause();motorAudio.pause();}else{enableAmbient();if(firing&&weaponIndex<3)gunAudio.play().catch(()=>{});}showToast(paused?'SIMULATION PAUSED':'SIMULATION RESUMED');});
document.getElementById('camera').addEventListener('click',e=>{cameraMode=(cameraMode+1)%3;e.currentTarget.textContent=['CLOSE CAM','GUN CAM','WIDE CAM'][cameraMode];e.currentTarget.classList.toggle('active',cameraMode!==0);showToast(['CLOSE THIRD-PERSON','FIRST-PERSON GUN SIGHT','WIDE THIRD-PERSON'][cameraMode]);});
document.getElementById('shop').addEventListener('click',()=>{enableAmbient();refreshShop();document.getElementById('shopPanel').style.display='block';paused=true;document.getElementById('pause').textContent='RESUME';});
document.getElementById('restart').addEventListener('click',()=>{
 targets.forEach(removeTarget);targets.length=0;kills=0;diverted=0;shots=0;wave=1;waveSpawnsLeft=3;baseIntegrity=100;ammo=Math.round([450,450,500,30,24][weaponIndex]*(1+ammoUpgrade*.12));spawnClock=.5;fireClock=0;paused=false;firing=false;gunAudio.pause();gunAudio.currentTime=0;document.getElementById('fire').classList.remove('active');document.getElementById('fire').textContent=weaponIndex===3?'DEPLOY DECOY':weaponIndex===4?'LAUNCH':'FIRE OFF';document.getElementById('pause').textContent='PAUSE';showToast('MISSION RESTARTED');updateHud();
});
document.getElementById('closeShop').addEventListener('click',()=>{document.getElementById('shopPanel').style.display='none';paused=false;document.getElementById('pause').textContent='PAUSE';});
function buyUpgrade(key,cost,label){
 if(credits<cost){showToast('NOT ENOUGH CREDITS');return;}
 credits-=cost;if(key==='ammo')ammoUpgrade++;if(key==='aim')aimUpgrade++;if(key==='rate')rateUpgrade++;
 persist();refreshShop();showToast(label+' UPGRADED');
}
document.getElementById('buyAmmo').addEventListener('click',()=>buyUpgrade('ammo',180+ammoUpgrade*120,'AMMO RESERVE'));
document.getElementById('buyAim').addEventListener('click',()=>buyUpgrade('aim',240+aimUpgrade*160,'FIRE CONTROL'));
document.getElementById('buyRate').addEventListener('click',()=>buyUpgrade('rate',300+rateUpgrade*200,'RAPID FEED'));
document.getElementById('quality').addEventListener('change',e=>{
 const high=e.target.selectedIndex===1;renderer.setPixelRatio(Math.min(window.devicePixelRatio||1,high?1.5:1));renderer.shadowMap.enabled=high;sun.shadow.mapSize.set(high?1024:512,high?1024:512);showToast(high?'HIGH GRAPHICS':'PERFORMANCE GRAPHICS');
});

let dragging=false,lastX=0,lastY=0;
canvas.addEventListener('pointerdown',e=>{enableAmbient();dragging=true;lastX=e.clientX;lastY=e.clientY;canvas.setPointerCapture(e.pointerId);});
canvas.addEventListener('pointermove',e=>{if(!dragging||tracking||paused)return;if(motorAudio.paused)motorAudio.play().catch(()=>{});const dx=e.clientX-lastX,dy=e.clientY-lastY;lastX=e.clientX;lastY=e.clientY;weaponYaw.rotation.y=THREE.MathUtils.clamp(weaponYaw.rotation.y-dx*.005,-1.35,1.35);weaponPitch.rotation.x=THREE.MathUtils.clamp(weaponPitch.rotation.x+dy*.003,-.16,.72);});
canvas.addEventListener('pointerup',()=>{dragging=false;motorAudio.pause();motorAudio.currentTime=0;});canvas.addEventListener('pointercancel',()=>{dragging=false;motorAudio.pause();motorAudio.currentTime=0;});

let last=performance.now();
function animate(now){
 requestAnimationFrame(animate);
 const dt=Math.min((now-last)/1000,.05);last=now;
 if(!paused){
   if(firing&&weaponIndex<3&&gunAudio.paused)gunAudio.play().catch(()=>{});if((!firing||weaponIndex>=3)&&!gunAudio.paused)gunAudio.pause();
   if(tracking){const t=chooseTarget();if(t){if(motorAudio.paused&&audioUnlocked)motorAudio.play().catch(()=>{});const a=aimAngles(t);weaponYaw.rotation.y=THREE.MathUtils.damp(weaponYaw.rotation.y,a.yaw,2.5,dt);weaponPitch.rotation.x=THREE.MathUtils.damp(weaponPitch.rotation.x,a.pitch,2.5,dt);}else if(!dragging)motorAudio.pause();}else if(!dragging)motorAudio.pause();
   if(firing){fireClock-=dt;if(fireClock<=0){fireClock=(weaponIndex===2?.065:weaponIndex<3?.085:weaponIndex===3?.35:.55)*Math.pow(.91,rateUpgrade);fireOnce();}}
   if(weaponIndex<3)barrelCluster.rotation.z+=dt*(firing?weaponIndex===2?34:22:0);
   spawnClock-=dt;
   const aliveCount=targets.filter(t=>t.alive).length;
   const maySpawn=freeMode?aliveCount<6:(waveSpawnsLeft>0&&aliveCount<3);
   if(spawnClock<=0&&maySpawn){
     const typePool=weaponIndex===4?(Math.random()<.7?['missile']:['drone']):weaponIndex===3?(environmentIndex===2&&Math.random()<.38?['missile']:['fighter','heli','drone','bomber']):(Math.random()<(environmentIndex===2?.38:.18)?['missile']:['fighter','heli','drone','bomber']);
     addTarget(typePool[Math.floor(Math.random()*typePool.length)]);
     if(!freeMode)waveSpawnsLeft--;
     spawnClock=freeMode?2.2:.9;
   }
   if(!freeMode&&waveSpawnsLeft===0&&targets.every(t=>!t.alive)&&!paused){
     wave++;waveSpawnsLeft=Math.min(6,3+Math.floor(wave/2));spawnClock=3;showToast('WAVE '+wave+' INCOMING');
   }
   if(targets.length>24){for(let i=targets.length-1;i>=0;i--)if(!targets[i].alive)targets.splice(i,1);}
   targets.forEach(t=>{
     if(!t.alive)return;
     t.phase+=dt;t.x-=t.side*t.speed*dt;t.z+=dt*(t.kind==='missile'?5.5:t.kind==='drone'?1.6:.55);t.y+=Math.sin(t.phase*1.6)*dt*.42;
     t.obj.position.set(t.x,t.y,t.z);
     t.obj.rotation.z=Math.sin(t.phase)*.035;
     if(t.z>7){baseIntegrity=Math.max(0,baseIntegrity-(t.kind==='bomber'?22:t.kind==='missile'?28:12));removeTarget(t);showToast('BASE HIT  •  INTEGRITY '+baseIntegrity+'%');if(baseIntegrity<=0){paused=true;firing=false;gunAudio.pause();document.getElementById('pause').textContent='RESUME';showToast('BASE COMPROMISED  •  RESTART MISSION');}}else if(Math.abs(t.x)>37){removeTarget(t);}
   });
   
   tracers.forEach((x,i)=>{x.life-=dt;x.line.material.opacity=Math.max(0,x.life/.12);if(x.life<=0){scene.remove(x.line);x.line.geometry.dispose();x.line.material.dispose();tracers.splice(i,1);}});
   explosions.forEach((x,i)=>{x.life-=dt;const k=1-x.life/x.max;x.group.scale.setScalar(.4+k*1.9);x.group.children.forEach(m=>{m.material.opacity=Math.max(0,x.life/x.max);});if(x.life<=0){scene.remove(x.group);explosions.splice(i,1);}});
   decoyEffects.forEach((x,i)=>{x.life-=dt;const k=1-x.life/x.max;x.ring.scale.setScalar(1+k*3.5);x.ring.material.opacity=Math.max(0,x.life/x.max);if(x.life<=0){scene.remove(x.ring);x.ring.geometry.dispose();x.ring.material.dispose();decoyEffects.splice(i,1);}});
   if(toastClock>0){toastClock-=dt;if(toastClock<=0)document.getElementById('toast').style.opacity='0';}
   if(cameraMode===2){camera.position.lerp(new THREE.Vector3(0,6.2,15),dt*1.5);camera.lookAt(0,1,-18);}
   else if(cameraMode===1){
     weaponPitch.updateMatrixWorld(true);
     const eye=new THREE.Vector3(0,.95,1.05).applyMatrix4(weaponPitch.matrixWorld);
     const aim=new THREE.Vector3(0,.95,-70).applyMatrix4(weaponPitch.matrixWorld);
     camera.position.copy(eye);camera.lookAt(aim);
   }else{camera.position.lerp(new THREE.Vector3(0,3.2,8.3),dt*1.5);camera.lookAt(0,1.2,-14);}
 }
 renderer.render(scene,camera);
 if(Math.floor(now/250)!==Math.floor((now-dt*1000)/250))updateHud();
}
window.addEventListener('resize',()=>{camera.aspect=innerWidth/innerHeight;camera.updateProjectionMatrix();renderer.setSize(innerWidth,innerHeight);renderer.setPixelRatio(Math.min(window.devicePixelRatio||1,1.25));});
refreshShop();updateHud();
window.__GAD_READY=true;if(window.GADBridge&&typeof window.GADBridge.onGameReady==='function')window.GADBridge.onGameReady();window.__GAD_STATS=()=>({webgl2:renderer.capabilities.isWebGL2,loadedModels:[...window.__GAD_MODELS],modelErrors:[...window.__GAD_MODEL_ERRORS],liveTargets:targets.filter(t=>t.alive).length,weaponIndex,environmentIndex,yaw:weaponYaw.rotation.y,pitch:weaponPitch.rotation.x});
document.getElementById('loading').style.display='none';
requestAnimationFrame(animate);
