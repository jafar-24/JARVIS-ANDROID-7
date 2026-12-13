// ==================================================
// JARVIS CORE 7.0
// PROJECT NIGHTFALL
// ADVANCED VOICE ENGINE
// Creator: Jafar Muhammad Lawal
// ==================================================

"use strict";

// ==================================================
// BACKEND CONFIGURATION
// ==================================================

const JARVIS_API =
    "https://jarvis-core-7-api.jafarmuhammadlawal312.workers.dev";

// ==================================================
// SYSTEM CONFIGURATION
// ==================================================

const JARVIS = {
    name: "JARVIS CORE 7.0",
    version: "7.0",
    creator: "Jafar Muhammad Lawal",

    initialized: false,
    voiceActive: false,
    voiceRequested: false,

    recognition: null,
    recognitionTimer: null,

    scene: null,
    camera: null,
    renderer: null,
    reactor: null,
    rings: [],
    particles: null,
    animationId: null,

    processing: false,
    audio: null
};

// ==================================================
// INITIALIZATION
// ==================================================

document.addEventListener("DOMContentLoaded", () => {

    initializeSystem();
    initializeReactor();
    initializeParticles();
    initializeCommands();
    updateNetworkStatus();

});

function initializeSystem() {

    JARVIS.initialized = true;

    updateText("system-status", "CORE ONLINE");
    updateText("reactor-state", "REACTOR OPERATIONAL");
    updateText("ai-status", "READY");
    updateText("voice-status", "STANDBY");

    console.log("JARVIS CORE 7.0 initialized.");

}

// ==================================================
// THREE.JS 3D REACTOR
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

    JARVIS.renderer.domElement.style.position = "absolute";
    JARVIS.renderer.domElement.style.inset = "0";
    JARVIS.renderer.domElement.style.width = "100%";
    JARVIS.renderer.domElement.style.height = "100%";
    JARVIS.renderer.domElement.style.zIndex = "5";
    JARVIS.renderer.domElement.style.pointerEvents = "none";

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

    JARVIS.initialized = true;

    animateReactor();

}

// ==================================================
// REACTOR CORE
// ==================================================

function createReactorCore() {

    const geometry = new THREE.IcosahedronGeometry(
        1.05,
        3
    );

    const material = new THREE.MeshPhongMaterial({
        color: 0x00cfff,
        emissive: 0x003f88,
        shininess: 100,
        transparent: true,
        opacity: 0.95,
        wireframe: false
    });

    JARVIS.reactor = new THREE.Mesh(
        geometry,
        material
    );

    JARVIS.scene.add(JARVIS.reactor);

    const innerGeometry = new THREE.SphereGeometry(
        0.65,
        32,
        32
    );

    const innerMaterial = new THREE.MeshBasicMaterial({
        color: 0x8ffaff,
        transparent: true,
        opacity: 0.65
    });

    const innerSphere = new THREE.Mesh(
        innerGeometry,
        innerMaterial
    );

    JARVIS.reactor.add(innerSphere);

    const wireGeometry = new THREE.IcosahedronGeometry(
        1.18,
        2
    );

    const wireMaterial = new THREE.MeshBasicMaterial({
        color: 0x00eaff,
        wireframe: true,
        transparent: true,
        opacity: 0.45
    });

    const wireframe = new THREE.Mesh(
        wireGeometry,
        wireMaterial
    );

    JARVIS.reactor.add(wireframe);

}

// ==================================================
// ROTATING 3D RINGS
// ==================================================

function createReactorRings() {

    const ringConfigurations = [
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

    ringConfigurations.forEach(configuration => {

        const geometry = new THREE.TorusGeometry(
            configuration.radius,
            configuration.tube,
            12,
            120
        );

        const material = new THREE.MeshBasicMaterial({
            color: configuration.color,
            transparent: true,
            opacity: 0.85
        });

        const ring = new THREE.Mesh(
            geometry,
            material
        );

        ring.rotation.set(
            ...configuration.rotation
        );

        JARVIS.scene.add(ring);

        JARVIS.rings.push(ring);

    });

}

// ==================================================
// ENERGY PARTICLES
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

    const material = new THREE.PointsMaterial({
        color: 0x00eaff,
        size: 0.025,
        transparent: true,
        opacity: 0.8,
        sizeAttenuation: true
    });

    JARVIS.particles = new THREE.Points(
        geometry,
        material
    );

    JARVIS.scene.add(JARVIS.particles);

}

// ==================================================
// LIGHTING ENGINE
// ==================================================

function createLighting() {

    const ambient = new THREE.AmbientLight(
        0x245577,
        1.5
    );

    JARVIS.scene.add(ambient);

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
// ANIMATION ENGINE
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
// SCREEN RESIZING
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
// GROQ AI CONNECTION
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

    JARVIS.processing = true;

    updateText("ai-status", "PROCESSING");
    updateText("reactor-state", "AI THINKING");

    try {

        const response = await fetch(
            JARVIS_API + "/api/chat",
            {
                method: "POST",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({
                    message: message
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

        if (!data.reply) {
            throw new Error("JARVIS returned an empty response.");
        }

        addMessage(
            "JARVIS",
            data.reply,
            "jarvis-message"
        );

        updateText("ai-status", "ONLINE");

        // Voice failure must not break AI chat.
        await speakWithFishAudio(data.reply);

    } catch (error) {

        console.error("JARVIS AI ERROR:", error);

        addMessage(
            "JARVIS",
            "I cannot reach my AI backend right now. Please check your internet connection and try again.",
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
// CHAT MESSAGE DISPLAY
// ==================================================

function addMessage(sender, message, className) {

    const conversation = document.getElementById(
        "conversation"
    );

    if (!conversation) return;

    const element = document.createElement("p");

    element.className = className;

    element.textContent = sender + ": " + message;

    conversation.appendChild(element);

    conversation.scrollTop =
        conversation.scrollHeight;

}

// ==================================================
// MODULE CONTROLS
// ==================================================

function openModule(module) {

    const modules = {
        memory: "Memory System",
        vision: "Vision Intelligence",
        tasks: "Autonomous Operations",
        security: "Cybersecurity Intelligence"
    };

    const name = modules[module];

    if (!name) return;

    addMessage(
        "JARVIS",
        name + " module is awaiting backend integration.",
        "jarvis-message"
    );

}

// ==================================================
// FISH AUDIO SPEECH GENERATION
// ==================================================

async function speakWithFishAudio(text) {

    if (!text || !text.trim()) return false;

    try {

        updateText("voice-status", "GENERATING VOICE");

        const response = await fetch(
            JARVIS_API + "/api/voice",
            {
                method: "POST",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({
                    text: text.trim()
                })
            }
        );

        if (!response.ok) {

            const errorText = await response.text();

            throw new Error(
                "HTTP " + response.status + ": " +
                errorText.substring(0, 300)
            );

        }

        const audioBlob = await response.blob();

        if (!audioBlob.size) {
            throw new Error("Fish Audio returned empty audio.");
        }

        if (JARVIS.audio) {
            JARVIS.audio.pause();
            JARVIS.audio = null;
        }

        const audioUrl = URL.createObjectURL(audioBlob);

        const audio = new Audio(audioUrl);

        JARVIS.audio = audio;

        audio.onplay = () => {

            updateText("voice-status", "SPEAKING");
            updateText("reactor-state", "VOICE ACTIVE");

        };

        audio.onended = () => {

            URL.revokeObjectURL(audioUrl);

            if (JARVIS.audio === audio) {
                JARVIS.audio = null;
            }

            updateText("voice-status", "STANDBY");

            updateText(
                "reactor-state",
                "REACTOR OPERATIONAL"
            );

        };

        audio.onerror = () => {

            URL.revokeObjectURL(audioUrl);

            if (JARVIS.audio === audio) {
                JARVIS.audio = null;
            }

            updateText("voice-status", "AUDIO PLAYBACK ERROR");

        };

        await audio.play();

        return true;

    } catch (error) {

        console.error("FISH AUDIO ERROR:", error);

        updateText("voice-status", "VOICE UNAVAILABLE");

        addMessage(
            "VOICE DIAGNOSTIC",
            error.message,
            "jarvis-message"
        );

        return false;

    }

}
// ==================================================
// ADVANCED VOICE RECOGNITION
// ==================================================

function toggleVoice() {

    if (JARVIS.voiceRequested) {
        stopVoiceRecognition();
        return;
    }

    const Recognition =
        window.SpeechRecognition ||
        window.webkitSpeechRecognition;

    if (!Recognition) {
        addMessage(
            "JARVIS",
            "Speech recognition is not supported by this WebView.",
            "jarvis-message"
        );
        return;
    }

    JARVIS.voiceRequested = true;

    if (!activateVoiceRecognition()) {
        JARVIS.voiceRequested = false;
        return;
    }

    startVoiceRecognition();

}

// ==================================================
// START LISTENING
// ==================================================

function startVoiceRecognition() {

    if (!JARVIS.voiceRequested) return;

    if (JARVIS.processing) return;

    if (!JARVIS.recognition) return;

    try {

        JARVIS.recognition.start();

    } catch (error) {

        console.error(
            "VOICE START ERROR:",
            error
        );

        scheduleVoiceRecognition();

    }

}

// ==================================================
// RECOGNITION EVENTS
// ==================================================

function initializeRecognitionEvents() {

    const recognition = JARVIS.recognition;

    if (!recognition) return;

    recognition.onstart = () => {

        JARVIS.voiceActive = true;

        updateText("voice-status", "LISTENING");

        updateText("reactor-state", "VOICE ACTIVE");

    };

    recognition.onresult = event => {

        const transcript =
            event.results[0][0].transcript.trim();

        if (!transcript) return;

        const input = document.getElementById(
            "command-input"
        );

        if (!input) return;

        input.value = transcript;

        updateText("voice-status", "PROCESSING");

        sendCommand();

    };

    recognition.onerror = event => {

        console.error(
            "SPEECH RECOGNITION ERROR:",
            event.error
        );

        if (event.error === "not-allowed") {

            JARVIS.voiceRequested = false;

            addMessage(
                "JARVIS",
                "Microphone permission was denied. Please allow microphone access.",
                "jarvis-message"
            );

        }

        updateText("voice-status", "LISTENING ERROR");

    };

    recognition.onend = () => {

        JARVIS.voiceActive = false;

        if (JARVIS.voiceRequested) {
            scheduleVoiceRecognition();
        } else {
            updateText("voice-status", "STANDBY");
        }

    };

}

// ==================================================
// AUTOMATIC LISTENING
// ==================================================

function scheduleVoiceRecognition() {

    clearTimeout(JARVIS.recognitionTimer);

    if (!JARVIS.voiceRequested) return;

    if (JARVIS.processing) return;

    if (!JARVIS.recognition) return;

    JARVIS.recognitionTimer = setTimeout(() => {

        if (
            JARVIS.voiceRequested &&
            !JARVIS.processing &&
            !JARVIS.voiceActive
        ) {

            startVoiceRecognition();

        }

    }, 900);

}

// ==================================================
// STOP VOICE MODE
// ==================================================

function stopVoiceRecognition() {

    JARVIS.voiceRequested = false;

    JARVIS.voiceActive = false;

    clearTimeout(JARVIS.recognitionTimer);

    if (JARVIS.recognition) {

        try {
            JARVIS.recognition.stop();
        } catch (error) {
            console.error(error);
        }

        JARVIS.recognition = null;

    }

    updateText("voice-status", "STANDBY");

    updateText(
        "reactor-state",
        "REACTOR OPERATIONAL"
    );

}

// ==================================================
// ACTIVATE RECOGNITION EVENTS
// ==================================================

const originalVoiceToggle = toggleVoice;

// Replace the start function with event initialization.
function activateVoiceRecognition() {

    const Recognition =
        window.SpeechRecognition ||
        window.webkitSpeechRecognition;

    if (!Recognition) return false;

    JARVIS.recognition = new Recognition();

    JARVIS.recognition.lang = "en-NG";
    JARVIS.recognition.continuous = false;
    JARVIS.recognition.interimResults = false;

    initializeRecognitionEvents();

    return true;

}

// ==================================================
// NETWORK STATUS
// ==================================================

function updateNetworkStatus() {

    const update = () => {

        updateText(
            "network-status",
            navigator.onLine
                ? "CONNECTED"
                : "OFFLINE"
        );

    };

    update();

    window.addEventListener("online", update);
    window.addEventListener("offline", update);

}

// ==================================================
// UTILITIES
// ==================================================

function updateText(id, value) {

    const element = document.getElementById(id);

    if (element) {
        element.textContent = value;
    }

}

// ==================================================
// END OF JARVIS CORE 7.0 ENGINE
// PROJECT NIGHTFALL
// ==================================================