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

    recognitionTimer: null,

    scene: null,
    camera: null,
    renderer: null,
    reactor: null,
    rings: [],
    particles: null,
    animationId: null,

    audioContext: null,
    audioSource: null,
    audioUnlocked: false,
    audioPlaybackResolve: null,

    history: [],
    memories: [],
    tasks: [],

    currentModule: null,
    pendingContacts: []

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

        container.appendChild(
            JARVIS.renderer.domElement
        );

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

        ring.rotation.set(
            ...configuration.rotation
        );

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
        0x00eaff,
        3,
        20
    );

    mainLight.position.set(3, 3, 4);

    JARVIS.scene.add(mainLight);

    const blueLight = new THREE.PointLight(
        0x0066ff,
        2,
        20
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
            pulse,
            pulse,
            pulse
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

    JARVIS.history =
        JARVIS.history.slice(-30);

    saveStorage(
        STORAGE.history,
        JARVIS.history
    );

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
// LOCAL REPLY
// ==================================================

function localReply(message) {

    addMessage(
        "JARVIS",
        message,
        "jarvis-message"
    );

    saveConversation(
        "assistant",
        message
    );

    if (JARVIS.voiceRequested) {

        speakWithFishAudio(message).then(() => {

            scheduleVoiceRecognition();

        });

    }

}

// ==================================================
// ANDROID DEVICE BRIDGE CHECK
// ==================================================

function androidBridgeAvailable(method) {

    return !!(
        window.AndroidVoice &&
        typeof window.AndroidVoice[method] === "function"
    );

}

// ==================================================
// DEVICE COMMAND EXECUTION
// ==================================================

function executeDeviceCommand(method, argument) {

    if (!androidBridgeAvailable(method)) {

        localReply(
            "The Android device-control bridge is unavailable. Please check the installed application version."
        );

        return true;

    }

    try {

        window.AndroidVoice[method](argument);

    } catch (error) {

        console.error("DEVICE COMMAND ERROR:", error);

        localReply(
            "I could not execute that device command."
        );

    }

    return true;

}

// ==================================================
// DEVICE COMMAND DETECTION
// ==================================================

function handleDeviceCommand(message) {

    const text = message
        .trim()
        .replace(/[.!?]+$/g, "");

    const lower = text.toLowerCase();

    // OPEN APPLICATIONS

    const appMatch = lower.match(
        /^(?:please\s+)?(?:open|launch|start|run)\s+(youtube|tiktok|whatsapp|chrome)(?:\s+app)?$/
    );

    if (appMatch) {

        const app = appMatch[1];

        return executeDeviceCommand(
            "openApp",
            app
        );

    }

    // YOUTUBE SEARCH

    const youtubeMatch = text.match(
        /^(?:please\s+)?(?:search|find|look)\s+(?:on\s+)?youtube\s+(?:for\s+)?(.+)$/i
    );

    if (youtubeMatch) {

        return executeDeviceCommand(
            "searchYouTube",
            youtubeMatch[1].trim()
        );

    }

    // GOOGLE SEARCH

    const googleMatch = text.match(
        /^(?:please\s+)?(?:search|find|look)\s+(?:on\s+)?google\s+(?:for\s+)?(.+)$/i
    );

    if (googleMatch) {

        return executeDeviceCommand(
            "searchGoogle",
            googleMatch[1].trim()
        );

    }

    // GENERAL WEB SEARCH

    const webMatch = text.match(
        /^(?:please\s+)?(?:search the web|search online|search the internet|search web)\s+(?:for\s+)?(.+)$/i
    );

    if (webMatch) {

        return executeDeviceCommand(
            "searchGoogle",
            webMatch[1].trim()
        );

    }

    // OPEN WEBSITE

    const websiteMatch = text.match(
        /^(?:please\s+)?(?:open|visit|go to)\s+(?:the\s+)?(?:website\s+)?([a-z0-9.-]+\.[a-z]{2,}(?:\/[^\s]*)?)$/i
    );

    if (websiteMatch) {

        return executeDeviceCommand(
            "openWebsite",
            websiteMatch[1]
        );

    }

    // CONTACT SEARCH

    const contactMatch = text.match(
        /^(?:please\s+)?(?:find|search for|search|look up)\s+(?:the\s+)?contact\s+(.+)$/i
    );

    if (contactMatch) {

        return executeDeviceCommand(
            "searchContacts",
            contactMatch[1].trim()
        );

    }

    // CALL CONTACT

    const callMatch = text.match(
        /^(?:please\s+)?(?:call|dial)\s+(.+)$/i
    );

    if (callMatch) {

        return executeDeviceCommand(
            "callContact",
            callMatch[1].trim()
        );

    }

    // BLUETOOTH SETTINGS

    if (
        /\b(bluetooth)\b/.test(lower) &&
        /\b(open|settings|turn on|turn off|enable|disable)\b/.test(lower)
    ) {

        localReply(
            "Opening Bluetooth settings. You can change Bluetooth there."
        );

        return executeDeviceCommand(
            "openSettings",
            "bluetooth"
        );

    }

    // WI-FI SETTINGS

    if (
        /\b(wi-?fi)\b/.test(lower) &&
        /\b(open|settings|turn on|turn off|enable|disable)\b/.test(lower)
    ) {

        localReply(
            "Opening Wi-Fi settings. You can change Wi-Fi there."
        );

        return executeDeviceCommand(
            "openSettings",
            "wifi"
        );

    }

    // MOBILE DATA SETTINGS

    if (
        /\b(mobile data|mobile network|cellular data)\b/.test(lower) &&
        /\b(open|settings|turn on|turn off|enable|disable)\b/.test(lower)
    ) {

        localReply(
            "Opening mobile network settings. Android restricts direct mobile-data switching for ordinary apps."
        );

        return executeDeviceCommand(
            "openSettings",
            "mobile data"
        );

    }

    // GENERAL SETTINGS

    if (
        /^(?:please\s+)?(?:open|show)\s+(?:my\s+)?phone settings$/i.test(text)
    ) {

        return executeDeviceCommand(
            "openSettings",
            "general"
        );

    }

    // SOUND SETTINGS

    if (
        /^(?:please\s+)?open sound settings$/i.test(text)
    ) {

        return executeDeviceCommand(
            "openSettings",
            "sound"
        );

    }

    // DISPLAY SETTINGS

    if (
        /^(?:please\s+)?open display settings$/i.test(text)
    ) {

        return executeDeviceCommand(
            "openSettings",
            "display"
        );

    }

    return false;

}

// ==================================================
// CHAT ENGINE
// ==================================================

async function sendCommand() {

    const input = document.getElementById(
        "command-input"
    );

    if (!input || JARVIS.processing) return;

    const message = input.value.trim();

    if (!message) return;

    addMessage(
        "SIR",
        message,
        "user-message"
    );

    input.value = "";

    saveConversation(
        "user",
        message
    );

    // MEMORY COMMANDS

    if (handleMemoryCommand(message)) {
        return;
    }

    // ANDROID DEVICE COMMANDS

    if (handleDeviceCommand(message)) {
        return;
    }

    JARVIS.processing = true;

    updateText("ai-status", "PROCESSING");
    updateText("reactor-state", "AI THINKING");

    try {

        const history = getConversationHistory()
            .slice(0, -1);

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
                data.details ||
                data.error ||
                "AI request failed."
            );

        }

        if (!data.reply || !data.reply.trim()) {

            throw new Error(
                "JARVIS returned an empty response."
            );

        }

        addMessage(
            "JARVIS",
            data.reply,
            "jarvis-message"
        );

        saveConversation(
            "assistant",
            data.reply
        );

        updateText("ai-status", "ONLINE");

        if (data.time && data.time.local) {

            console.log(
                "JARVIS LOCAL TIME:",
                data.time.local
            );

        }

        if (data.searchUsed) {

            console.log(
                "TAVILY SOURCES:",
                data.sources
            );

        }

        if (JARVIS.voiceRequested) {

            await speakWithFishAudio(data.reply);

        }

    } catch (error) {

        console.error("JARVIS AI ERROR:", error);

        const errorReply =
            "I'm having trouble connecting to my AI service. Please try again.";

        addMessage(
            "JARVIS",
            errorReply,
            "jarvis-message"
        );

        updateText("ai-status", "CONNECTION ERROR");

    } finally {

        JARVIS.processing = false;

        updateText(
            "reactor-state",
            "REACTOR OPERATIONAL"
        );

        if (JARVIS.voiceRequested) {

            scheduleVoiceRecognition();

        }

    }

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
// CHAT DISPLAY
// ==================================================

function addMessage(sender, message, className) {

    const conversation = document.getElementById(
        "conversation"
    );

    if (!conversation) return;

    const element = document.createElement("p");

    element.className = className || "";

    element.textContent =
        sender + ": " + message;

    conversation.appendChild(element);

    conversation.scrollTop =
        conversation.scrollHeight;

}

// ==================================================
// MODULE INITIALIZATION
// ==================================================

function initializeModules() {

    updateMemoryStatus();

    console.log(
        "NIGHTFALL MODULE SYSTEM INITIALIZED"
    );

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

                <button
                    onclick="closeModule()"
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

        if (event.target === overlay) {
            closeModule();
        }

    });

    document.body.appendChild(overlay);

    return overlay;

}

// ==================================================
// OPEN MODULE
// ==================================================

function openModule(module) {

    const overlay = createModuleWindow();

    const title = document.getElementById(
        "module-title"
    );

    const content = document.getElementById(
        "module-content"
    );

    const modules = {

        memory: {
            title: "MEMORY INTELLIGENCE",
            render: renderMemoryModule
        },

        vision: {
            title: "VISION INTELLIGENCE",
            render: renderVisionModule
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

            saveStorage(
                STORAGE.memories,
                JARVIS.memories
            );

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
        moduleText(
            "SAVED MEMORIES: " + JARVIS.memories.length
        )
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

        row.appendChild(
            moduleText(memory.content)
        );

        row.appendChild(
            moduleButton("DELETE MEMORY", () => {

                JARVIS.memories =
                    JARVIS.memories.filter(item =>
                        item.id !== memory.id
                    );

                saveStorage(
                    STORAGE.memories,
                    JARVIS.memories
                );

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

    const text = message.trim();

    const match = text.match(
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

        saveStorage(
            STORAGE.memories,
            JARVIS.memories
        );

        updateMemoryStatus();

        const reply =
            "I've saved that memory on this device, Sir.";

        addMessage("JARVIS", reply, "jarvis-message");

        saveConversation("assistant", reply);

        if (JARVIS.voiceRequested) {

            speakWithFishAudio(reply).then(() => {
                scheduleVoiceRecognition();
            });

        }

        return true;

    }

    if (
        /what do you remember|show my memories|list my memories/i.test(text)
    ) {

        const result = JARVIS.memories.length
            ? JARVIS.memories.map(item => item.content).join("; ")
            : "I don't have any saved memories yet.";

        addMessage("JARVIS", result, "jarvis-message");

        saveConversation("assistant", result);

        if (JARVIS.voiceRequested) {

            speakWithFishAudio(result).then(() => {
                scheduleVoiceRecognition();
            });

        }

        return true;

    }

    return false;

}

// ==================================================
// VISION MODULE
// ==================================================

function renderVisionModule(container) {

    container.appendChild(
        moduleText("VISION INTELLIGENCE INTERFACE")
    );

    container.appendChild(
        moduleText(
            "Select an image to preview it. AI image analysis requires a vision-capable backend connection."
        )
    );

    const fileInput = document.createElement("input");

    fileInput.type = "file";
    fileInput.accept = "image/*";

    fileInput.style.cssText = `
        display:block;
        width:100%;
        padding:12px;
        background:#10283d;
        color:white;
        margin:12px 0;
        border-radius:7px;
    `;

    const preview = document.createElement("img");

    preview.style.cssText = `
        display:none;
        max-width:100%;
        max-height:300px;
        margin-top:15px;
        border:1px solid #00cfff;
        border-radius:8px;
    `;

    fileInput.addEventListener("change", () => {

        const file = fileInput.files[0];

        if (!file) return;

        if (!file.type.startsWith("image/")) {

            alert("Please select an image.");

            return;

        }

        if (file.size > 8 * 1024 * 1024) {

            alert("Please select an image smaller than 8 MB.");

            return;

        }

        const reader = new FileReader();

        reader.onload = () => {

            preview.src = reader.result;

            preview.style.display = "block";

        };

        reader.readAsDataURL(file);

    });

    container.appendChild(fileInput);
    container.appendChild(preview);

}

// ==================================================
// TASKS MODULE
// ==================================================

function renderTasksModule(container) {

    container.replaceChildren();

    container.appendChild(
        moduleText("AUTONOMOUS TASK MANAGEMENT")
    );

    const input = moduleInput(
        "Enter a new task..."
    );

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

            saveStorage(
                STORAGE.tasks,
                JARVIS.tasks
            );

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
                task.completed
                    ? "MARK INCOMPLETE"
                    : "MARK COMPLETE",
                () => {

                    task.completed = !task.completed;

                    saveStorage(
                        STORAGE.tasks,
                        JARVIS.tasks
                    );

                    renderTasksModule(container);

                }
            )
        );

        row.appendChild(
            moduleButton("DELETE TASK", () => {

                JARVIS.tasks =
                    JARVIS.tasks.filter(item =>
                        item.id !== task.id
                    );

                saveStorage(
                    STORAGE.tasks,
                    JARVIS.tasks
                );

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
// AUDIO INITIALIZATION
// ==================================================

function initializeAudio() {

    if (JARVIS.audioContext) {
        return JARVIS.audioContext;
    }

    const AudioContextClass =
        window.AudioContext ||
        window.webkitAudioContext;

    if (!AudioContextClass) {

        throw new Error(
            "Web Audio is not supported."
        );

    }

    JARVIS.audioContext = new AudioContextClass();

    return JARVIS.audioContext;

}

// ==================================================
// AUDIO UNLOCK
// ==================================================

async function unlockJarvisAudio() {

    try {

        const context = initializeAudio();

        if (context.state === "suspended") {

            await context.resume();

        }

        JARVIS.audioUnlocked =
            context.state === "running";

        return JARVIS.audioUnlocked;

    } catch (error) {

        console.error("AUDIO UNLOCK ERROR:", error);

        return false;

    }

}

// ==================================================
// FISH AUDIO SPEECH
// ==================================================

async function speakWithFishAudio(text) {

    if (!text || !JARVIS.audioUnlocked) {
        return;
    }

    // Stop microphone recognition before speaking.
    stopVoiceRecognition();

    // Stop any previous audio before starting new playback.
    stopCurrentAudio();

    JARVIS.speaking = true;

    updateText("voice-status", "SPEAKING");

    try {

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
                "Fish Audio request failed: " +
                response.status
            );

        }

        const audioData = await response.arrayBuffer();

        const context = initializeAudio();

        if (context.state === "suspended") {
            await context.resume();
        }

        const audioBuffer = await context.decodeAudioData(
            audioData
        );

        // Voice may have been switched off while fetching audio.
        if (!JARVIS.voiceRequested) {

            JARVIS.speaking = false;

            return;

        }

        const source = context.createBufferSource();

        source.buffer = audioBuffer;

        source.connect(context.destination);

        JARVIS.audioSource = source;

        // Wait until playback actually finishes.
        await new Promise(resolve => {

            let completed = false;

            const finishPlayback = () => {

                if (completed) return;

                completed = true;

                if (JARVIS.audioSource === source) {
                    JARVIS.audioSource = null;
                }

                JARVIS.speaking = false;

                JARVIS.audioPlaybackResolve = null;

                resolve();

            };

            JARVIS.audioPlaybackResolve = finishPlayback;

            source.onended = finishPlayback;

            try {

                source.start(0);

            } catch (error) {

                finishPlayback();

                throw error;

            }

        });

        if (JARVIS.voiceRequested) {

            updateText("voice-status", "LISTENING");

        } else {

            updateText("voice-status", "STANDBY");

        }

    } catch (error) {

        console.error("FISH AUDIO ERROR:", error);

        JARVIS.speaking = false;

        updateText("voice-status", "VOICE ERROR");

    }

}

// ==================================================
// STOP CURRENT AUDIO
// ==================================================

function stopCurrentAudio() {

    const source = JARVIS.audioSource;

    JARVIS.audioSource = null;

    if (source) {

        try {

            source.onended = null;

            source.stop();

            source.disconnect();

        } catch (error) {

            console.warn("AUDIO STOP:", error);

        }

    }

    JARVIS.speaking = false;

    if (JARVIS.audioPlaybackResolve) {

        const resolve = JARVIS.audioPlaybackResolve;

        JARVIS.audioPlaybackResolve = null;

        resolve();

    }

}
// ==================================================
// VOICE TOGGLE
// ==================================================

async function toggleVoice() {

    if (JARVIS.voiceRequested) {

        JARVIS.voiceRequested = false;

        stopVoiceRecognition();

        stopCurrentAudio();

        JARVIS.voiceActive = false;

        updateText("voice-status", "STANDBY");

        return;

    }

    const unlocked = await unlockJarvisAudio();

    if (!unlocked) {

        console.warn(
            "Audio could not be unlocked. Voice output may be unavailable."
        );

    }

    JARVIS.voiceRequested = true;

    updateText("voice-status", "LISTENING");

    startVoiceRecognition();

}

// ==================================================
// START ANDROID SPEECH RECOGNITION
// ==================================================

function startVoiceRecognition() {

    if (
        !JARVIS.voiceRequested ||
        JARVIS.processing ||
        JARVIS.speaking ||
        JARVIS.recognitionStarting ||
        JARVIS.voiceActive
    ) {
        return;
    }

    if (
        !window.AndroidVoice ||
        typeof window.AndroidVoice.startListening !== "function"
    ) {

        console.error(
            "AndroidVoice bridge is unavailable."
        );

        updateText("voice-status", "VOICE UNAVAILABLE");

        return;

    }

    try {

        JARVIS.recognitionStarting = true;

        window.AndroidVoice.startListening();

    } catch (error) {

        console.error(
            "VOICE START ERROR:",
            error
        );

        JARVIS.recognitionStarting = false;
        JARVIS.voiceActive = false;

        updateText("voice-status", "VOICE ERROR");

        scheduleVoiceRecognition();

    }

}

// ==================================================
// STOP SPEECH RECOGNITION
// ==================================================

function stopVoiceRecognition() {

    clearTimeout(JARVIS.recognitionTimer);

    JARVIS.recognitionTimer = null;

    JARVIS.recognitionStarting = false;

    JARVIS.voiceActive = false;

    if (
        window.AndroidVoice &&
        typeof window.AndroidVoice.stopListening === "function"
    ) {

        try {

            window.AndroidVoice.stopListening();

        } catch (error) {

            console.error(
                "VOICE STOP ERROR:",
                error
            );

        }

    }

}

// ==================================================
// SCHEDULE RECOGNITION
// ==================================================

function scheduleVoiceRecognition() {

    clearTimeout(JARVIS.recognitionTimer);

    JARVIS.recognitionTimer = null;

    if (!JARVIS.voiceRequested) return;

    JARVIS.recognitionTimer = setTimeout(() => {

        if (!JARVIS.voiceRequested) return;

        if (JARVIS.processing || JARVIS.speaking) {

            scheduleVoiceRecognition();

            return;

        }

        if (
            JARVIS.voiceActive ||
            JARVIS.recognitionStarting
        ) {
            return;
        }

        startVoiceRecognition();

    }, 600);

}

// ==================================================
// ANDROID NATIVE SPEECH CALLBACKS
// ==================================================

window.onNativeSpeechResult = function(transcript) {

    JARVIS.recognitionStarting = false;

    JARVIS.voiceActive = false;

    if (!transcript || !transcript.trim()) {

        scheduleVoiceRecognition();

        return;

    }

    const input = document.getElementById(
        "command-input"
    );

    if (!input) {

        scheduleVoiceRecognition();

        return;

    }

    input.value = transcript.trim();

    sendCommand();

};

// ==================================================
// NATIVE SPEECH STATUS
// ==================================================

window.onNativeSpeechStatus = function(status) {

    console.log(
        "NATIVE VOICE STATUS:",
        status
    );

    const state = String(status).toUpperCase();

    if (state.includes("LISTEN")) {

        JARVIS.recognitionStarting = false;

        JARVIS.voiceActive = true;

        updateText("voice-status", "LISTENING");

    }

    if (state.includes("PROCESS")) {

        JARVIS.recognitionStarting = false;

        JARVIS.voiceActive = false;

        updateText("voice-status", "PROCESSING");

    }

};

// ==================================================
// NATIVE SPEECH ERROR
// ==================================================

window.onNativeSpeechError = function(message) {

    console.error(
        "NATIVE SPEECH ERROR:",
        message
    );

    JARVIS.recognitionStarting = false;

    JARVIS.voiceActive = false;

    updateText(
        "voice-status",
        "VOICE ERROR"
    );

    if (JARVIS.voiceRequested) {

        scheduleVoiceRecognition();

    }

};

// ==================================================
// ANDROID DEVICE RESULT
// ==================================================

window.onDeviceResult = function(message) {

    console.log(
        "ANDROID DEVICE RESULT:",
        message
    );

    addMessage(
        "JARVIS",
        message,
        "jarvis-message"
    );

    saveConversation(
        "assistant",
        message
    );

};

// ==================================================
// ANDROID DEVICE ERROR
// ==================================================

window.onDeviceError = function(message) {

    console.error(
        "ANDROID DEVICE ERROR:",
        message
    );

    addMessage(
        "JARVIS",
        message,
        "jarvis-message"
    );

    saveConversation(
        "assistant",
        message
    );

};

// ==================================================
// ANDROID CONTACT RESULTS
// ==================================================

window.onDeviceContactsResult = function(contacts) {

    if (!Array.isArray(contacts)) return;

    JARVIS.pendingContacts = contacts;

    const conversation = document.getElementById(
        "conversation"
    );

    if (!conversation) return;

    const panel = document.createElement("div");

    panel.style.cssText = `
        background:#061a30;
        border:1px solid #00cfff;
        border-radius:10px;
        padding:12px;
        margin:12px 0;
    `;

    const heading = document.createElement("p");

    heading.textContent = "CONTACT SEARCH RESULTS";

    heading.style.cssText = `
        color:#00eaff;
        font-weight:bold;
    `;

    panel.appendChild(heading);

    if (contacts.length === 0) {

        const empty = document.createElement("p");

        empty.textContent = "No matching contacts found.";

        panel.appendChild(empty);

    }

    contacts.forEach(contact => {

        const row = document.createElement("div");

        row.style.cssText = `
            background:#0a2035;
            border:1px solid #164c70;
            border-radius:7px;
            padding:10px;
            margin:8px 0;
        `;

        const details = document.createElement("p");

        details.textContent =
            contact.name + " — " + contact.number;

        details.style.cssText = `
            color:#e8faff;
            overflow-wrap:anywhere;
        `;

        const callButton = document.createElement("button");

        callButton.textContent = "OPEN DIALER";

        callButton.style.cssText = `
            background:#082b45;
            border:1px solid #00cfff;
            color:#e8faff;
            padding:10px;
            border-radius:7px;
            width:100%;
            cursor:pointer;
        `;

        callButton.addEventListener("click", () => {

            if (
                window.AndroidVoice &&
                typeof window.AndroidVoice.callContact === "function"
            ) {

                window.AndroidVoice.callContact(
                    contact.name
                );

            }

        });

        row.appendChild(details);
        row.appendChild(callButton);

        panel.appendChild(row);

    });

    conversation.appendChild(panel);

    conversation.scrollTop =
        conversation.scrollHeight;

};

// ==================================================
// GLOBAL ERROR REPORTING
// ==================================================

window.addEventListener("error", event => {

    console.error(
        "JARVIS JAVASCRIPT ERROR:",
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
// FINAL SYSTEM MESSAGE
// ==================================================

console.log(
    "JARVIS CORE 7.0 — PROJECT NIGHTFALL LOADED"
);