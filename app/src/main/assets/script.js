// ==================================================
// JARVIS CORE 7.0
// PROJECT NIGHTFALL
// ADVANCED INTELLIGENCE ENGINE
// Creator: Jafar Muhammad Lawal
// ==================================================

"use strict";

// ==================================================
// BACKEND
// ==================================================

const JARVIS_API =
"https://jarvis-core-7-api.jafarmuhammadlawal312.workers.dev";

// ==================================================
// STORAGE
// ==================================================

const STORAGE = {
    history: "nightfall_conversation_v1",
    memories: "nightfall_memories_v1",
    tasks: "nightfall_tasks_v1"
};

// ==================================================
// MAIN SYSTEM
// ==================================================

const JARVIS = {

    name: "JARVIS CORE 7.0",
    version: "7.0",
    creator: "Jafar Muhammad Lawal",

    initialized: false,
    processing: false,

    voiceActive: false,
    voiceRequested: false,
    speaking: false,
    recognitionStarting: false,
    isInStandby: false,

    recognitionTimer: null,

    scene: null,
    camera: null,
    renderer: null,
    reactor: null,
    rings: [],
    particles: null,
    animationId: null,

    audio: null,
    audioContext: null,
    audioSource: null,
    audioUnlocked: false,

    history: [],
    memories: [],
    tasks: [],
    installedApps: [],

    currentModule: null,
    currentVisionMode: null,
    visionActive: false

};

// ==================================================
// STORAGE FUNCTIONS
// ==================================================

function loadStorage(key, fallback) {

    try {
        const value = localStorage.getItem(key);
        return value ? JSON.parse(value) : fallback;
    } catch (error) {
        console.error("STORAGE ERROR:", error);
        return fallback;
    }

}

function saveStorage(key, value) {

    try {
        localStorage.setItem(key, JSON.stringify(value));
        return true;
    } catch (error) {
        console.error("STORAGE SAVE ERROR:", error);
        return false;
    }

}

// ==================================================
// DOM HELPER
// ==================================================

function updateText(id, value) {

    const element = document.getElementById(id);

    if (element) {
        element.textContent = value;
    }

}

// ==================================================
// STARTUP
// ==================================================

document.addEventListener("DOMContentLoaded", () => {

    try {

        JARVIS.history = loadStorage(STORAGE.history, []);
        JARVIS.memories = loadStorage(STORAGE.memories, []);
        JARVIS.tasks = loadStorage(STORAGE.tasks, []);

        initializeSystem();
        initializeReactor();
        initializeCommands();
        initializeModules();
        initializeAudio();

        requestInstalledApps();
        updateNetworkStatus();
        updateMemoryStatus();

    } catch (error) {

        console.error("STARTUP ERROR:", error);
        updateText("system-status", "STARTUP ERROR");

    }

});

// ==================================================
// SYSTEM INITIALIZATION
// ==================================================

function initializeSystem() {

    JARVIS.initialized = true;

    updateText("system-status", "CORE ONLINE");
    updateText("reactor-state", "REACTOR OPERATIONAL");
    updateText("ai-status", "READY");
    updateText("voice-status", "STANDBY");
    updateText("vision-status", "STANDBY");

    console.log("JARVIS CORE 7.0 ONLINE");

}

// ==================================================
// NETWORK STATUS
// ==================================================

async function updateNetworkStatus() {

    updateText("network-status", "CHECKING");

    try {

        const response = await fetch(
            JARVIS_API + "/api/status"
        );

        if (!response.ok) {
            throw new Error("Backend unavailable");
        }

        const data = await response.json();

        if (!data.success) {
            throw new Error("Backend reported an error");
        }

        updateText("network-status", "ONLINE");

        console.log("BACKEND STATUS:", data);

    } catch (error) {

        console.error("NETWORK ERROR:", error);
        updateText("network-status", "OFFLINE");

    }

}

// ==================================================
// THREE.JS REACTOR
// ==================================================

function initializeReactor() {

    if (typeof THREE === "undefined") {
        console.error("Three.js failed to load.");
        return;
    }

    const container = document.getElementById(
        "reactor-container"
    );

    if (!container) return;

    const width = container.clientWidth;
    const height = container.clientHeight;

    if (!width || !height) return;

    try {

        JARVIS.scene = new THREE.Scene();

        JARVIS.camera = new THREE.PerspectiveCamera(
            45,
            width / height,
            0.1,
            1000
        );

        JARVIS.camera.position.z = 7;

        JARVIS.renderer = new THREE.WebGLRenderer({
            alpha: true,
            antialias: true,
            powerPreference: "high-performance"
        });

        JARVIS.renderer.setPixelRatio(
            Math.min(window.devicePixelRatio || 1, 1.5)
        );

        JARVIS.renderer.setSize(width, height);

        JARVIS.renderer.domElement.style.cssText =
            "position:absolute;inset:0;width:100%;height:100%;z-index:5;pointer-events:none;";

        container.appendChild(JARVIS.renderer.domElement);

        container.querySelectorAll(
            ".reactor-ring, .reactor-core, .reactor-glow"
        ).forEach(element => {
            element.style.display = "none";
        });

        createReactorCore();
        createReactorRings();
        createReactorParticles();
        createLighting();

        animateReactor();

    } catch (error) {

        console.error("REACTOR ERROR:", error);

    }

}

// ==================================================
// REACTOR CORE
// ==================================================

function createReactorCore() {

    const geometry = new THREE.IcosahedronGeometry(1.05, 3);

    const material = new THREE.MeshPhongMaterial({
        color: 0x00cfff,
        emissive: 0x003f88,
        shininess: 100,
        transparent: true,
        opacity: 0.95
    });

    JARVIS.reactor = new THREE.Mesh(
        geometry,
        material
    );

    JARVIS.scene.add(JARVIS.reactor);

    const inner = new THREE.Mesh(
        new THREE.SphereGeometry(0.65, 32, 32),
        new THREE.MeshBasicMaterial({
            color: 0x8ffaff,
            transparent: true,
            opacity: 0.65
        })
    );

    JARVIS.reactor.add(inner);

    const wire = new THREE.Mesh(
        new THREE.IcosahedronGeometry(1.18, 2),
        new THREE.MeshBasicMaterial({
            color: 0x00eaff,
            wireframe: true,
            transparent: true,
            opacity: 0.45
        })
    );

    JARVIS.reactor.add(wire);

}

// ==================================================
// REACTOR RINGS
// ==================================================

function createReactorRings() {

    const configurations = [
        {
            radius: 1.55,
            tube: 0.025,
            color: 0x00eaff,
            rotation: [1.1, 0.2, 0]
        },
        {
            radius: 1.85,
            tube: 0.018,
            color: 0x087bff,
            rotation: [0.3, 1.1, 0.4]
        },
        {
            radius: 2.15,
            tube: 0.015,
            color: 0xffffff,
            rotation: [1.5, 0.4, 0.8]
        }
    ];

    configurations.forEach(configuration => {

        const ring = new THREE.Mesh(
            new THREE.TorusGeometry(
                configuration.radius,
                configuration.tube,
                12,
                120
            ),
            new THREE.MeshBasicMaterial({
                color: configuration.color,
                transparent: true,
                opacity: 0.85
            })
        );

        ring.rotation.set(...configuration.rotation);

        JARVIS.scene.add(ring);
        JARVIS.rings.push(ring);

    });

}

// ==================================================
// PARTICLES
// ==================================================

function createReactorParticles() {

    const count = 700;
    const positions = new Float32Array(count * 3);

    for (let i = 0; i < count; i++) {

        positions[i * 3] =
            (Math.random() - 0.5) * 7;

        positions[i * 3 + 1] =
            (Math.random() - 0.5) * 7;

        positions[i * 3 + 2] =
            (Math.random() - 0.5) * 7;

    }

    const geometry = new THREE.BufferGeometry();

    geometry.setAttribute(
        "position",
        new THREE.BufferAttribute(positions, 3)
    );

    JARVIS.particles = new THREE.Points(
        geometry,
        new THREE.PointsMaterial({
            color: 0x00eaff,
            size: 0.025,
            transparent: true,
            opacity: 0.8
        })
    );

    JARVIS.scene.add(JARVIS.particles);

}

// ==================================================
// LIGHTING
// ==================================================

function createLighting() {

    JARVIS.scene.add(
        new THREE.AmbientLight(0x245577, 1.5)
    );

    const mainLight = new THREE.PointLight(
        0x00eaff, 3, 20
    );

    mainLight.position.set(3, 3, 4);
    JARVIS.scene.add(mainLight);

    const blueLight = new THREE.PointLight(
        0x0066ff, 2, 20
    );

    blueLight.position.set(-3, -2, 3);
    JARVIS.scene.add(blueLight);

}

// ==================================================
// ANIMATION
// ==================================================

function animateReactor() {

    if (!JARVIS.renderer) return;

    JARVIS.animationId = requestAnimationFrame(
        animateReactor
    );

    const time = performance.now() * 0.001;

    if (JARVIS.reactor) {

        JARVIS.reactor.rotation.y = time * 0.45;
        JARVIS.reactor.rotation.x = time * 0.25;

        const pulse = 1 + Math.sin(time * 2) * 0.035;

        JARVIS.reactor.scale.set(
            pulse, pulse, pulse
        );

    }

    JARVIS.rings.forEach((ring, index) => {

        ring.rotation.x += 0.002 * (index + 1);
        ring.rotation.y += 0.003 * (index + 1);

    });

    if (JARVIS.particles) {

        JARVIS.particles.rotation.y = time * 0.025;
        JARVIS.particles.rotation.x = time * 0.015;

    }

    JARVIS.renderer.render(
        JARVIS.scene,
        JARVIS.camera
    );

}

// ==================================================
// RESIZE
// ==================================================

window.addEventListener("resize", () => {

    if (!JARVIS.renderer || !JARVIS.camera) return;

    const container = document.getElementById(
        "reactor-container"
    );

    if (!container) return;

    const width = container.clientWidth;
    const height = container.clientHeight;

    if (!width || !height) return;

    JARVIS.camera.aspect = width / height;
    JARVIS.camera.updateProjectionMatrix();

    JARVIS.renderer.setSize(width, height);

});
// ==================================================
// COMMAND SYSTEM
// ==================================================

function initializeCommands() {

    const input = document.getElementById(
        "command-input"
    );

    if (!input) return;

    input.addEventListener("keydown", event => {

        if (event.key === "Enter") {
            event.preventDefault();
            sendCommand();
        }

    });

}

// ==================================================
// CONVERSATION HISTORY
// ==================================================

function saveConversation(role, content) {

    JARVIS.history.push({
        role,
        content,
        timestamp: Date.now()
    });

    JARVIS.history = JARVIS.history.slice(-30);

    saveStorage(STORAGE.history, JARVIS.history);

}

function getConversationHistory() {

    return JARVIS.history
        .slice(-12)
        .map(item => ({
            role: item.role,
            content: item.content
        }));

}

// ==================================================
// MEMORY CONTEXT
// ==================================================

function getMemoryContext() {

    return JARVIS.memories
        .map(item => item.content)
        .join("\n")
        .slice(0, 6000);

}

// ==================================================
// CHAT DISPLAY
// ==================================================

function addMessage(sender, message, className) {

    const conversation = document.getElementById(
        "conversation"
    );

    if (!conversation) return;

    const element = document.createElement("p");

    element.className = className || "";
    element.textContent = sender + ": " + message;

    conversation.appendChild(element);
    conversation.scrollTop = conversation.scrollHeight;

}

// ==================================================
// ANDROID BRIDGE
// ==================================================

function androidBridgeAvailable(method) {

    return !!(
        window.AndroidVoice &&
        typeof window.AndroidVoice[method] === "function"
    );

}

function executeDeviceCommand(method, argument) {

    if (!androidBridgeAvailable(method)) {

        addMessage(
            "JARVIS",
            "The Android device-control bridge is unavailable.",
            "jarvis-message"
        );

        return true;

    }

    try {

        window.AndroidVoice[method](argument);

    } catch (error) {

        console.error("DEVICE COMMAND ERROR:", error);

        addMessage(
            "JARVIS",
            "I could not execute that device command.",
            "jarvis-message"
        );

    }

    return true;

}

// ==================================================
// INSTALLED APPLICATION DISCOVERY
// ==================================================

function requestInstalledApps() {

    if (!androidBridgeAvailable("getInstalledApps")) return;

    try {
        window.AndroidVoice.getInstalledApps();
    } catch (error) {
        console.error("APPLICATION DISCOVERY ERROR:", error);
    }

}

window.onInstalledAppsResult = function(apps) {

    if (!Array.isArray(apps)) return;

    JARVIS.installedApps = apps.filter(app =>
        app && typeof app.name === "string"
    );

    console.log(
        "DISCOVERED APPLICATIONS:",
        JARVIS.installedApps.length
    );

};

// ==================================================
// APPLICATION LAUNCH
// ==================================================

function normalizeAppName(name) {

    return String(name || "")
        .toLowerCase()
        .replace(/\s+/g, " ")
        .trim();

}

function detectApplicationLaunch(message) {

    const text = String(message || "")
        .trim()
        .replace(/[.!?]+$/g, "");

    const match = text.match(
        /^(?:please\s+)?(?:open|launch|start|run)\s+(.+?)(?:\s+app)?$/i
    );

    if (!match) return null;

    const appName = match[1]
        .trim()
        .replace(/^the\s+/i, "");

    const excluded = [
        "settings",
        "phone settings",
        "bluetooth settings",
        "wifi settings",
        "wi-fi settings",
        "sound settings",
        "display settings",
        "mobile data settings",
        "website",
        "web",
        "internet",
        "google search",
        "youtube search",
        "camera settings"
    ];

    if (excluded.includes(normalizeAppName(appName))) {
        return null;
    }

    return appName || null;

}

function handleApplicationLaunch(message) {

    const appName = detectApplicationLaunch(message);

    if (!appName) return false;

    return executeDeviceCommand("openApp", appName);

}

// ==================================================
// DEVICE COMMAND DETECTION
// ==================================================

function handleDeviceCommand(message) {

    const text = message.trim().replace(/[.!?]+$/g, "");
    const lower = text.toLowerCase();

    if (handleApplicationLaunch(text)) return true;

    const youtubeMatch = text.match(
        /^(?:please\s+)?(?:search|find|look)\s+(?:on\s+)?youtube\s+(?:for\s+)?(.+)$/i
    );

    if (youtubeMatch) {
        return executeDeviceCommand(
            "searchYouTube",
            youtubeMatch[1].trim()
        );
    }

    const googleMatch = text.match(
        /^(?:please\s+)?(?:search|find|look)\s+(?:on\s+)?google\s+(?:for\s+)?(.+)$/i
    );

    if (googleMatch) {
        return executeDeviceCommand(
            "searchGoogle",
            googleMatch[1].trim()
        );
    }

    const webMatch = text.match(
        /^(?:please\s+)?(?:search the web|search online|search the internet|search web)\s+(?:for\s+)?(.+)$/i
    );

    if (webMatch) {
        return executeDeviceCommand(
            "searchGoogle",
            webMatch[1].trim()
        );
    }

    const websiteMatch = text.match(
        /^(?:please\s+)?(?:open|visit|go to)\s+(?:the\s+)?(?:website\s+)?([a-z0-9.-]+\.[a-z]{2,}(?:\/[^\s]*)?)$/i
    );

    if (websiteMatch) {
        return executeDeviceCommand(
            "openWebsite",
            websiteMatch[1]
        );
    }

    const contactMatch = text.match(
        /^(?:please\s+)?(?:find|search for|search|look up)\s+(?:the\s+)?contact\s+(.+)$/i
    );

    if (contactMatch) {
        return executeDeviceCommand(
            "searchContacts",
            contactMatch[1].trim()
        );
    }

    const callMatch = text.match(
        /^(?:please\s+)?(?:call|dial)\s+(.+)$/i
    );

    if (callMatch) {
        return executeDeviceCommand(
            "callContact",
            callMatch[1].trim()
        );
    }

    if (
        /\bbluetooth\b/.test(lower) &&
        /\b(open|settings|turn on|turn off|enable|disable)\b/.test(lower)
    ) {

        addMessage(
            "JARVIS",
            "Opening Bluetooth settings.",
            "jarvis-message"
        );

        return executeDeviceCommand("openSettings", "bluetooth");

    }

    if (
        /\bwi-?fi\b/.test(lower) &&
        /\b(open|settings|turn on|turn off|enable|disable)\b/.test(lower)
    ) {

        addMessage(
            "JARVIS",
            "Opening Wi-Fi settings.",
            "jarvis-message"
        );

        return executeDeviceCommand("openSettings", "wifi");

    }

    if (
        /\b(mobile data|mobile network|cellular data)\b/.test(lower) &&
        /\b(open|settings|turn on|turn off|enable|disable)\b/.test(lower)
    ) {

        addMessage(
            "JARVIS",
            "Opening mobile network settings. Android restricts direct mobile-data switching for ordinary apps.",
            "jarvis-message"
        );

        return executeDeviceCommand("openSettings", "mobile data");

    }

    if (
        /^(?:please\s+)?(?:open|show)\s+(?:my\s+)?phone settings$/i.test(text)
    ) {
        return executeDeviceCommand("openSettings", "general");
    }

    if (/^(?:please\s+)?open sound settings$/i.test(text)) {
        return executeDeviceCommand("openSettings", "sound");
    }

    if (/^(?:please\s+)?open display settings$/i.test(text)) {
        return executeDeviceCommand("openSettings", "display");
    }

    return false;

}

// ==================================================
// SEARCH DETECTION
// ==================================================

function shouldRequestSearch(message) {

    const keywords = [
        "latest",
        "today",
        "current",
        "currently",
        "right now",
        "recent",
        "news",
        "weather",
        "price",
        "exchange rate",
        "this week",
        "yesterday",
        "tomorrow",
        "2026",
        "2027",
        "search the web",
        "search online",
        "look online",
        "internet search"
    ];

    const text = message.toLowerCase();

    return keywords.some(keyword =>
        text.includes(keyword)
    );

}

// ==================================================
// CHAT ENGINE
// ==================================================

async function sendCommand() {

    const input = document.getElementById("command-input");

    if (!input || JARVIS.processing) return;

    const message = input.value.trim();

    if (!message) return;

    addMessage("SIR", message, "user-message");

    input.value = "";

    saveConversation("user", message);

    if (handleMemoryCommand(message)) return;

    if (handleDeviceCommand(message)) return;

    if (/^(?:open|show)\s+(?:camera\s+)?vision(?:\s+intelligence)?$/i.test(message)) {
        openModule("vision");
        return;
    }

    if (/^(?:stop|close)\s+(?:camera|vision)$/i.test(message)) {
        stopVisionMode();
        return;
    }

    JARVIS.processing = true;

    updateText("ai-status", "PROCESSING");
    updateText("reactor-state", "AI THINKING");

    try {

        const history = getConversationHistory().slice(0, -1);

        const response = await fetch(
            JARVIS_API + "/api/chat",
            {
                method: "POST",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({
                    message,
                    history,
                    memory: getMemoryContext(),
                    search: shouldRequestSearch(message)
                })
            }
        );

        const data = await response.json();

        if (!response.ok || !data.success) {
            throw new Error(
                data.details || data.error || "AI request failed."
            );
        }

        if (!data.reply || !data.reply.trim()) {
            throw new Error("JARVIS returned an empty response.");
        }

        addMessage("JARVIS", data.reply, "jarvis-message");

        saveConversation("assistant", data.reply);

        updateText("ai-status", "ONLINE");

        if (data.time && data.time.local) {
            console.log("JARVIS LOCAL TIME:", data.time.local);
        }

        if (data.searchUsed) {
            console.log("TAVILY SOURCES:", data.sources);
        }

        if (JARVIS.voiceRequested) {
            await speakWithFishAudio(data.reply);
        }

    } catch (error) {

        console.error("JARVIS AI ERROR:", error);

        addMessage(
            "JARVIS",
            "I'm having trouble connecting to my AI service. Please try again.",
            "jarvis-message"
        );

        updateText("ai-status", "CONNECTION ERROR");

    } finally {

        JARVIS.processing = false;

        updateText("reactor-state", "REACTOR OPERATIONAL");

        if (JARVIS.voiceRequested && !JARVIS.speaking) {
            scheduleVoiceRecognition();
        }

    }

}
// ==================================================
// MODULE INITIALIZATION
// ==================================================

function initializeModules() {

    updateMemoryStatus();

    console.log("NIGHTFALL MODULE SYSTEM INITIALIZED");

}

// ==================================================
// MODULE WINDOW
// ==================================================

function createModuleWindow() {

    let overlay = document.getElementById(
        "jarvis-module-overlay"
    );

    if (overlay) return overlay;

    overlay = document.createElement("div");

    overlay.id = "jarvis-module-overlay";

    overlay.style.cssText = `
        position:fixed;
        inset:0;
        z-index:9999;
        background:rgba(0,5,18,.94);
        display:none;
        align-items:center;
        justify-content:center;
        padding:18px;
        box-sizing:border-box;
        backdrop-filter:blur(12px);
    `;

    overlay.innerHTML = `
        <div style="
            width:100%;
            max-width:650px;
            max-height:85vh;
            overflow:auto;
            background:#061426;
            border:1px solid #00cfff;
            border-radius:14px;
            padding:20px;
            color:#e8faff;
            box-sizing:border-box;
            box-shadow:0 0 35px rgba(0,200,255,.18);
        ">
            <div style="
                display:flex;
                justify-content:space-between;
                align-items:center;
                gap:10px;
                margin-bottom:20px;
            ">
                <h2 id="module-title"
                    style="color:#00eaff;margin:0;">
                    MODULE
                </h2>

                <button onclick="closeModule()"
                    style="
                        background:#10283d;
                        color:#fff;
                        border:1px solid #00cfff;
                        border-radius:7px;
                        padding:9px 14px;
                    ">
                    CLOSE
                </button>
            </div>

            <div id="module-content"></div>
        </div>
    `;

    overlay.addEventListener("click", event => {
        if (event.target === overlay) closeModule();
    });

    document.body.appendChild(overlay);

    return overlay;

}

// ==================================================
// OPEN MODULE
// ==================================================

function openModule(module) {

    if (module === "vision") {

        const workspace = document.getElementById(
            "vision-workspace"
        );

        if (workspace) {
            workspace.hidden = false;
            workspace.scrollIntoView({
                behavior: "smooth",
                block: "center"
            });
            JARVIS.currentModule = "vision";
            updateVisionDisplay();
            return;
        }

    }

    const overlay = createModuleWindow();

    const title = document.getElementById("module-title");
    const content = document.getElementById("module-content");

    const modules = {

        memory: {
            title: "MEMORY INTELLIGENCE",
            render: renderMemoryModule
        },

        tasks: {
            title: "AUTONOMOUS OPERATIONS",
            render: renderTasksModule
        },

        security: {
            title: "CYBERSECURITY INTELLIGENCE",
            render: renderSecurityModule
        }

    };

    const selected = modules[module];

    if (!selected) return;

    JARVIS.currentModule = module;

    title.textContent = selected.title;

    content.replaceChildren();

    selected.render(content);

    overlay.style.display = "flex";

}

// ==================================================
// CLOSE MODULE
// ==================================================

function closeModule() {

    const overlay = document.getElementById(
        "jarvis-module-overlay"
    );

    if (overlay) {
        overlay.style.display = "none";
    }

    const workspace = document.getElementById(
        "vision-workspace"
    );

    if (workspace) {
        workspace.hidden = true;
    }

    JARVIS.currentModule = null;

}

// ==================================================
// MODULE UI HELPERS
// ==================================================

function moduleButton(label, action) {

    const button = document.createElement("button");

    button.textContent = label;

    button.style.cssText = `
        background:#082b45;
        border:1px solid #00cfff;
        color:#e8faff;
        padding:12px;
        border-radius:8px;
        margin:5px 0;
        width:100%;
        cursor:pointer;
    `;

    button.addEventListener("click", action);

    return button;

}

function moduleInput(placeholder) {

    const input = document.createElement("input");

    input.placeholder = placeholder;

    input.style.cssText = `
        width:100%;
        box-sizing:border-box;
        padding:13px;
        margin:8px 0;
        background:#020b18;
        border:1px solid #087bff;
        color:white;
        border-radius:7px;
    `;

    return input;

}

function moduleText(text) {

    const element = document.createElement("p");

    element.textContent = text;

    element.style.cssText = `
        color:#b9d9e9;
        line-height:1.6;
    `;

    return element;

}

// ==================================================
// MEMORY MODULE
// ==================================================

function renderMemoryModule(container) {

    container.replaceChildren();

    container.appendChild(
        moduleText("JARVIS PERSONAL MEMORY DATABASE")
    );

    const input = moduleInput(
        "Enter information to remember..."
    );

    container.appendChild(input);

    container.appendChild(
        moduleButton("SAVE MEMORY", () => {

            const value = input.value.trim();

            if (!value) return;

            if (value.length > 500) {
                alert("Memory is too long.");
                return;
            }

            JARVIS.memories.push({
                id: Date.now(),
                content: value,
                created: new Date().toISOString()
            });

            saveStorage(STORAGE.memories, JARVIS.memories);

            updateMemoryStatus();
            renderMemoryModule(container);

            addMessage(
                "JARVIS",
                "Memory saved on this device.",
                "jarvis-message"
            );

        })
    );

    container.appendChild(
        moduleText("SAVED MEMORIES: " + JARVIS.memories.length)
    );

    JARVIS.memories.forEach(memory => {

        const row = document.createElement("div");

        row.style.cssText = `
            background:#0a2035;
            border:1px solid #164c70;
            padding:12px;
            border-radius:8px;
            margin:9px 0;
        `;

        row.appendChild(moduleText(memory.content));

        row.appendChild(
            moduleButton("DELETE MEMORY", () => {

                JARVIS.memories = JARVIS.memories.filter(
                    item => item.id !== memory.id
                );

                saveStorage(STORAGE.memories, JARVIS.memories);

                updateMemoryStatus();
                renderMemoryModule(container);

            })
        );

        container.appendChild(row);

    });

}

// ==================================================
// MEMORY STATUS
// ==================================================

function updateMemoryStatus() {

    updateText(
        "memory-status",
        JARVIS.memories.length + " SAVED"
    );

}

// ==================================================
// MEMORY COMMANDS
// ==================================================

function handleMemoryCommand(message) {

    const match = message.trim().match(
        /^(?:remember that|remember|save this memory:)\s+(.+)$/i
    );

    if (match) {

        const value = match[1].trim();

        if (!value || value.length > 500) {

            addMessage(
                "JARVIS",
                "Please provide a memory of 500 characters or fewer.",
                "jarvis-message"
            );

            return true;

        }

        JARVIS.memories.push({
            id: Date.now(),
            content: value,
            created: new Date().toISOString()
        });

        saveStorage(STORAGE.memories, JARVIS.memories);

        updateMemoryStatus();

        const reply = "I've saved that memory on this device, Sir.";

        addMessage("JARVIS", reply, "jarvis-message");
        saveConversation("assistant", reply);

        if (JARVIS.voiceRequested) {
            speakWithFishAudio(reply);
        }

        return true;

    }

    if (
        /what do you remember|show my memories|list my memories/i.test(message)
    ) {

        const result = JARVIS.memories.length
            ? JARVIS.memories.map(item => item.content).join("; ")
            : "I don't have any saved memories yet.";

        addMessage("JARVIS", result, "jarvis-message");

        saveConversation("assistant", result);

        if (JARVIS.voiceRequested) {
            speakWithFishAudio(result);
        }

        return true;

    }

    return false;

}

// ==================================================
// TASKS MODULE
// ==================================================

function renderTasksModule(container) {

    container.replaceChildren();

    container.appendChild(
        moduleText("AUTONOMOUS TASK MANAGEMENT")
    );

    const input = moduleInput("Enter a new task...");

    container.appendChild(input);

    container.appendChild(
        moduleButton("ADD TASK", () => {

            const value = input.value.trim();

            if (!value) return;

            JARVIS.tasks.push({
                id: Date.now(),
                title: value,
                completed: false,
                created: new Date().toISOString()
            });

            saveStorage(STORAGE.tasks, JARVIS.tasks);

            renderTasksModule(container);

        })
    );

    const completed = JARVIS.tasks.filter(
        task => task.completed
    ).length;

    container.appendChild(
        moduleText(
            "TOTAL TASKS: " + JARVIS.tasks.length +
            " | COMPLETED: " + completed
        )
    );

    JARVIS.tasks.forEach(task => {

        const row = document.createElement("div");

        row.style.cssText = `
            background:#0a2035;
            border:1px solid #164c70;
            padding:12px;
            border-radius:8px;
            margin:9px 0;
        `;

        row.appendChild(
            moduleText(
                (task.completed ? "✓ " : "○ ") + task.title
            )
        );

        row.appendChild(
            moduleButton(
                task.completed ? "MARK INCOMPLETE" : "MARK COMPLETE",
                () => {

                    task.completed = !task.completed;

                    saveStorage(STORAGE.tasks, JARVIS.tasks);

                    renderTasksModule(container);

                }
            )
        );

        row.appendChild(
            moduleButton("DELETE TASK", () => {

                JARVIS.tasks = JARVIS.tasks.filter(
                    item => item.id !== task.id
                );

                saveStorage(STORAGE.tasks, JARVIS.tasks);

                renderTasksModule(container);

            })
        );

        container.appendChild(row);

    });

}

// ==================================================
// SECURITY MODULE
// ==================================================

function renderSecurityModule(container) {

    container.replaceChildren();

    container.appendChild(
        moduleText("JARVIS CYBERSECURITY OPERATIONS")
    );

    const checks = [
        "Review application permissions.",
        "Check for outdated software.",
        "Use strong, unique passwords.",
        "Enable multi-factor authentication.",
        "Avoid suspicious downloads.",
        "Protect API keys and passwords."
    ];

    checks.forEach(check => {

        const row = document.createElement("div");

        row.style.cssText = `
            padding:12px;
            margin:8px 0;
            background:#0a2035;
            border-left:3px solid #00dca0;
            border-radius:5px;
        `;

        row.textContent = "✓ " + check;

        container.appendChild(row);

    });

    container.appendChild(
        moduleText(
            "Device scanning and authorized security assessment are not yet connected."
        )
    );

}
// ==================================================
// VISION INTELLIGENCE
// ==================================================

function renderVisionModule(container) {

    container.replaceChildren();

    container.appendChild(
        moduleText("JARVIS CAMERA VISION INTELLIGENCE")
    );

    container.appendChild(
        moduleText(
            "Choose an on-device visual analysis mode. Camera images are processed locally."
        )
    );

    const modes = [
        ["OBJECT DETECTION", "objects"],
        ["TEXT RECOGNITION", "text"],
        ["QR CODE SCANNER", "qr"],
        ["FACE DETECTION", "faces"]
    ];

    modes.forEach(([label, mode]) => {

        container.appendChild(
            moduleButton(label, () => startVisionMode(mode))
        );

    });

    container.appendChild(
        moduleButton("STOP CAMERA", stopVisionMode)
    );

}

// ==================================================
// START VISION MODE
// ==================================================

function startVisionMode(mode) {

    const allowedModes = [
        "objects",
        "text",
        "qr",
        "faces"
    ];

    if (!allowedModes.includes(mode)) {
        console.error("INVALID VISION MODE:", mode);
        return;
    }

    if (!androidBridgeAvailable("startVision")) {

        visionError(
            "Camera Vision is unavailable. Check your installed Android app version."
        );

        return;

    }

    try {

        JARVIS.currentVisionMode = mode;
        JARVIS.visionActive = true;

        updateVisionDisplay();

        updateText("vision-status", "STARTING");
        updateText("vision-camera-status", "STARTING");

        const results = document.getElementById("vision-results");

        if (results) {
            results.textContent = "Starting camera analysis...";
        }

        window.AndroidVoice.startVision(mode);

    } catch (error) {

        console.error("VISION START ERROR:", error);

        visionError(error.message);

    }

}

// ==================================================
// STOP VISION MODE
// ==================================================

function stopVisionMode() {

    try {

        if (androidBridgeAvailable("stopVision")) {
            window.AndroidVoice.stopVision();
        }

    } catch (error) {

        console.error("VISION STOP ERROR:", error);

    }

    JARVIS.visionActive = false;
    JARVIS.currentVisionMode = null;

    updateText("vision-status", "STANDBY");
    updateText("vision-camera-status", "OFFLINE");
    updateText("vision-active-mode", "NONE");
    updateText("vision-engine-status", "ON-DEVICE PROCESSING");

    const results = document.getElementById("vision-results");

    if (results) {
        results.textContent = "Camera stopped. Awaiting visual input...";
    }

}

// ==================================================
// VISION DISPLAY
// ==================================================

function updateVisionDisplay() {

    updateText(
        "vision-active-mode",
        JARVIS.currentVisionMode
            ? JARVIS.currentVisionMode.toUpperCase()
            : "NONE"
    );

    updateText(
        "vision-camera-status",
        JARVIS.visionActive ? "ACTIVE" : "OFFLINE"
    );

}

// ==================================================
// VISION RESULTS CALLBACK
// ==================================================

window.onVisionResult = function(result) {

    console.log("VISION RESULT:", result);

    let output = "";

    if (typeof result === "string") {

        output = result;

    } else {

        try {
            output = JSON.stringify(result, null, 2);
        } catch (error) {
            output = String(result);
        }

    }

    const results = document.getElementById("vision-results");

    if (results) {
        results.textContent = output;
    }

    updateText("vision-status", "ANALYZING");

};

// ==================================================
// VISION STATUS CALLBACK
// ==================================================

window.onVisionStatus = function(status) {

    console.log("VISION STATUS:", status);

    const value = String(status || "").toUpperCase();

    updateText("vision-engine-status", value);

    if (
        value.includes("STOP") ||
        value.includes("OFFLINE") ||
        value.includes("CLOSED")
    ) {

        JARVIS.visionActive = false;

        updateText("vision-status", "STANDBY");
        updateText("vision-camera-status", "OFFLINE");

    } else if (
        value.includes("ACTIVE") ||
        value.includes("START")
    ) {

        JARVIS.visionActive = true;

        updateText("vision-status", "ACTIVE");
        updateText("vision-camera-status", "ACTIVE");

    }

};

// ==================================================
// VISION ERROR CALLBACK
// ==================================================

window.onVisionError = function(error) {

    console.error("VISION ERROR:", error);

    visionError(error);

};

function visionError(error) {

    JARVIS.visionActive = false;

    updateText("vision-status", "ERROR");
    updateText("vision-camera-status", "ERROR");

    const results = document.getElementById("vision-results");

    if (results) {
        results.textContent = "VISION ERROR: " + String(error);
    }

}

// ==================================================
// VISION BUTTONS
// ==================================================

window.startVisionMode = startVisionMode;
window.stopVisionMode = stopVisionMode;

// ==================================================
// VISION MODULE INITIALIZATION
// ==================================================

console.log("VISION INTELLIGENCE: INITIALIZED");
// ==================================================
// AUDIO INITIALIZATION
// ==================================================

function initializeAudio() {

    try {

        JARVIS.audio = new Audio();
        JARVIS.audio.preload = "auto";

        JARVIS.audio.onended = () => {

            JARVIS.speaking = false;

            updateText("voice-status", "LISTENING");

            if (JARVIS.voiceRequested) {
                scheduleVoiceRecognition();
            }

        };

        JARVIS.audio.onerror = () => {

            JARVIS.speaking = false;

            console.error("JARVIS AUDIO PLAYBACK ERROR");

            updateText("voice-status", "VOICE ERROR");

            if (JARVIS.voiceRequested) {
                scheduleVoiceRecognition();
            }

        };

    } catch (error) {

        console.error("AUDIO INITIALIZATION ERROR:", error);

    }

}

// ==================================================
// AUDIO UNLOCK
// ==================================================

async function unlockJarvisAudio() {

    try {

        if (!JARVIS.audio) {
            initializeAudio();
        }

        JARVIS.audioUnlocked = true;

    } catch (error) {

        console.error("AUDIO UNLOCK ERROR:", error);

    }

}

// ==================================================
// FISH AUDIO TEXT TO SPEECH
// ==================================================

async function speakWithFishAudio(text) {

    if (!text || !text.trim()) return;

    if (!JARVIS.voiceRequested || JARVIS.isInStandby) return;

    try {

        stopVoiceRecognition();
        stopCurrentAudio();

        JARVIS.speaking = true;

        updateText("voice-status", "SPEAKING");

        const response = await fetch(
            JARVIS_API + "/api/voice",
            {
                method: "POST",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({
                    text: text
                })
            }
        );

        if (!response.ok) {
            throw new Error(
                "Fish Audio HTTP error: " + response.status
            );
        }

        const audioBlob = await response.blob();

        if (!audioBlob || audioBlob.size === 0) {
            throw new Error("Fish Audio returned empty audio.");
        }

        const audioUrl = URL.createObjectURL(audioBlob);

        if (!JARVIS.audio) {
            initializeAudio();
        }

        JARVIS.audio.src = audioUrl;

        JARVIS.audio.onended = () => {

            URL.revokeObjectURL(audioUrl);

            JARVIS.speaking = false;

            updateText("voice-status", "LISTENING");

            if (JARVIS.voiceRequested) {
                scheduleVoiceRecognition();
            }

        };

        JARVIS.audio.onerror = () => {

            URL.revokeObjectURL(audioUrl);

            JARVIS.speaking = false;

            updateText("voice-status", "VOICE ERROR");

            if (JARVIS.voiceRequested) {
                scheduleVoiceRecognition();
            }

        };

        await JARVIS.audio.play();

    } catch (error) {

        console.error("FISH AUDIO ERROR:", error);

        JARVIS.speaking = false;

        updateText("voice-status", "VOICE ERROR");

        if (JARVIS.voiceRequested) {
            scheduleVoiceRecognition();
        }

    }

}

// ==================================================
// STOP AUDIO
// ==================================================

function stopCurrentAudio() {

    try {

        if (JARVIS.audio) {

            JARVIS.audio.pause();
            JARVIS.audio.currentTime = 0;

        }

        JARVIS.speaking = false;

    } catch (error) {

        console.error("STOP AUDIO ERROR:", error);

    }

}

// ==================================================
// VOICE BUTTON
// ==================================================

function toggleVoice() {

    JARVIS.voiceRequested = !JARVIS.voiceRequested;

    const button = document.getElementById("voice-button");

    if (button) {

        button.textContent = JARVIS.voiceRequested
            ? "VOICE ON"
            : "VOICE";

    }

    if (JARVIS.voiceRequested) {

        unlockJarvisAudio();

        startVoiceRecognition();

        updateText("voice-status", "LISTENING");

    } else {

        stopVoiceRecognition();
        stopCurrentAudio();

        updateText("voice-status", "STANDBY");

    }

}

// ==================================================
// START VOICE RECOGNITION
// ==================================================

function startVoiceRecognition() {

    if (!JARVIS.voiceRequested) return;
    if (JARVIS.speaking) return;
    if (JARVIS.voiceActive) return;
    if (JARVIS.processing) return;

    if (!androidBridgeAvailable("startListening")) {

        updateText("voice-status", "INPUT UNAVAILABLE");

        return;

    }

    try {

        JARVIS.voiceActive = true;

        window.AndroidVoice.startListening();

    } catch (error) {

        JARVIS.voiceActive = false;

        console.error("VOICE RECOGNITION ERROR:", error);

        updateText("voice-status", "VOICE ERROR");

    }

}

// ==================================================
// STOP VOICE RECOGNITION
// ==================================================

function stopVoiceRecognition() {

    if (JARVIS.recognitionTimer) {

        clearTimeout(JARVIS.recognitionTimer);

        JARVIS.recognitionTimer = null;

    }

    try {

        if (androidBridgeAvailable("stopListening")) {
            window.AndroidVoice.stopListening();
        }

    } catch (error) {

        console.error("STOP RECOGNITION ERROR:", error);

    }

    JARVIS.voiceActive = false;

}

// ==================================================
// SCHEDULE VOICE RECOGNITION
// ==================================================

function scheduleVoiceRecognition() {

    if (!JARVIS.voiceRequested) return;
    if (JARVIS.speaking) return;
    if (JARVIS.processing) return;
    if (JARVIS.isInStandby) return;

    if (JARVIS.recognitionTimer) {
        clearTimeout(JARVIS.recognitionTimer);
    }

    JARVIS.recognitionTimer = setTimeout(() => {

        JARVIS.recognitionTimer = null;

        startVoiceRecognition();

    }, 1200);

}

// ==================================================
// STANDBY COMMAND DETECTION
// ==================================================

function isStandbyCommand(message) {

    return /\b(go to standby|enter standby|standby|stand by|sleep|go to sleep|power down|stop listening)\b/i
        .test(message);

}

function isWakeCommand(message) {

    return /\b(wake up|wake up jarvis|wake|come back online|resume operation)\b/i
        .test(message);

}

// ==================================================
// ENTER STANDBY
// ==================================================

function enterJarvisStandby() {

    JARVIS.isInStandby = true;

    stopCurrentAudio();

    if (JARVIS.recognitionTimer) {

        clearTimeout(JARVIS.recognitionTimer);

        JARVIS.recognitionTimer = null;

    }

    stopVoiceRecognition();

    updateText("voice-status", "STANDBY");

    console.log("JARVIS ENTERED STANDBY.");

}

// ==================================================
// WAKE JARVIS
// ==================================================

function wakeJarvis() {

    if (!JARVIS.isInStandby) return;

    JARVIS.isInStandby = false;

    updateText("voice-status", "LISTENING");

    console.log("JARVIS AWAKENED.");

    speakWithFishAudio("I'm back online, Sir.");

}

// ==================================================
// NATIVE SPEECH RESULT
// ==================================================

window.onNativeSpeechResult = function(recognizedText) {

    JARVIS.voiceActive = false;

    if (!recognizedText) {
        scheduleVoiceRecognition();
        return;
    }

    const message = String(recognizedText).trim();

    if (!message) {
        scheduleVoiceRecognition();
        return;
    }

    console.log("RECOGNIZED SPEECH:", message);

    if (JARVIS.isInStandby) {

        if (isWakeCommand(message)) {
            wakeJarvis();
        }

        return;

    }

    if (isStandbyCommand(message)) {

        enterJarvisStandby();

        return;

    }

    updateText("voice-status", "PROCESSING");

    const input = document.getElementById("command-input");

    if (!input) {

        console.error("COMMAND INPUT NOT FOUND.");

        scheduleVoiceRecognition();

        return;

    }

    input.value = message;

    sendCommand();

};

// ==================================================
// NATIVE SPEECH STATUS
// ==================================================

window.onNativeSpeechStatus = function(status) {

    console.log("NATIVE SPEECH STATUS:", status);

};

// ==================================================
// NATIVE SPEECH ERROR
// ==================================================

window.onNativeSpeechError = function(error) {

    JARVIS.voiceActive = false;

    console.error("NATIVE SPEECH ERROR:", error);

    updateText(
        "voice-status",
        JARVIS.isInStandby ? "STANDBY" : "VOICE ERROR"
    );

    if (JARVIS.voiceRequested && !JARVIS.isInStandby) {
        scheduleVoiceRecognition();
    }

};
// ==================================================
// ANDROID DEVICE CALLBACKS
// ==================================================

window.onDeviceResult = function(result) {

    console.log("DEVICE RESULT:", result);

    addMessage(
        "JARVIS",
        String(result),
        "jarvis-message"
    );

};

window.onDeviceError = function(error) {

    console.error("DEVICE ERROR:", error);

    addMessage(
        "JARVIS",
        "I couldn't complete that device command. " + String(error),
        "jarvis-message"
    );

};

window.onDeviceContactsResult = function(contacts) {

    console.log("CONTACT RESULTS:", contacts);

    addMessage(
        "JARVIS",
        Array.isArray(contacts) && contacts.length
            ? "Contact search completed."
            : "No matching contacts were found.",
        "jarvis-message"
    );

};

// ==================================================
// GLOBAL ERROR REPORTING
// ==================================================

window.addEventListener("error", event => {

    console.error(
        "JARVIS SYSTEM ERROR:",
        event.message,
        event.filename,
        event.lineno
    );

});

window.addEventListener("unhandledrejection", event => {

    console.error(
        "JARVIS ASYNC ERROR:",
        event.reason
    );

});

// ==================================================
// EXPOSE REQUIRED FUNCTIONS
// ==================================================

window.openModule = openModule;
window.closeModule = closeModule;
window.sendCommand = sendCommand;
window.toggleVoice = toggleVoice;

// ==================================================
// FINAL SYSTEM INFORMATION
// ==================================================

console.log("======================================");
console.log("JARVIS CORE 7.0 — PROJECT NIGHTFALL");
console.log("AI ENGINE: GROQ");
console.log("WEB SEARCH: TAVILY");
console.log("VOICE ENGINE: FISH AUDIO");
console.log("ANDROID BRIDGE: CONNECTED WHEN AVAILABLE");
console.log("CAMERA VISION: ANDROID ML KIT");
console.log("MEMORY: LOCAL STORAGE");
console.log("CREATOR: JAFAR MUHAMMAD LAWAL");
console.log("======================================");