'use strict';

const contextPath = window.location.pathname.replace(/\/(?:login|register)\.html$/i, '').replace(/\/$/, '');
const authApi = `${contextPath}/api/auth`;
let csrfToken = '';

async function authRequest(path, options = {}) {
    const headers = new Headers(options.headers || {});
    headers.set('Accept', 'application/json');
    if (options.body) headers.set('Content-Type', 'application/json; charset=UTF-8');
    if (options.method && options.method !== 'GET') headers.set('X-CSRF-Token', csrfToken);
    const response = await fetch(`${authApi}${path}`, { ...options, headers, credentials: 'same-origin' });
    const text = await response.text();
    let body = null;
    if (text) {
        try { body = JSON.parse(text); } catch (error) { body = null; }
    }
    if (!response.ok) throw new Error(body?.error || `La solicitud no se completó (HTTP ${response.status}).`);
    return body;
}

function showMessage(message, success = false) {
    const region = document.getElementById('form-message');
    region.textContent = message;
    region.classList.toggle('is-success', success);
    region.hidden = false;
}

function setBusy(form, busy, label) {
    const button = form.querySelector('button[type="submit"]');
    if (!button.dataset.originalLabel) button.dataset.originalLabel = button.innerHTML;
    button.disabled = busy;
    button.innerHTML = busy ? `${label}…` : button.dataset.originalLabel;
}

async function initializeAuth() {
    try {
        const csrf = await authRequest('/csrf');
        csrfToken = csrf.csrfToken;
    } catch (error) {
        showMessage('No se pudo iniciar una sesión segura. Comprueba que TechStore esté disponible.');
        return;
    }

    try {
        await authRequest('/session');
        window.location.replace(`${contextPath}/index.html`);
        return;
    } catch (error) { }

    document.querySelectorAll('[data-toggle-password]').forEach(button => {
        button.addEventListener('click', () => {
            const input = button.parentElement.querySelector('input');
            const visible = input.type === 'password';
            input.type = visible ? 'text' : 'password';
            button.textContent = visible ? 'Ocultar' : 'Mostrar';
            button.setAttribute('aria-label', visible ? 'Ocultar contraseña' : 'Mostrar contraseña');
        });
    });

    const loginForm = document.getElementById('login-form');
    if (loginForm) loginForm.addEventListener('submit', iniciarSesion);
    const registerForm = document.getElementById('register-form');
    if (registerForm) registerForm.addEventListener('submit', registrarCuenta);

    if (new URLSearchParams(window.location.search).get('registro') === 'correcto') {
        showMessage('Cuenta creada correctamente. Ya puedes iniciar sesión.', true);
    }
}

async function iniciarSesion(event) {
    event.preventDefault();
    const form = event.currentTarget;
    setBusy(form, true, 'Iniciando sesión');
    try {
        await authRequest('/login', {
            method: 'POST',
            body: JSON.stringify({ email: form.elements.email.value.trim(), password: form.elements.password.value })
        });
        window.location.assign(`${contextPath}/index.html`);
    } catch (error) {
        showMessage(error.message);
    } finally {
        setBusy(form, false);
    }
}

async function registrarCuenta(event) {
    event.preventDefault();
    const form = event.currentTarget;
    if (form.elements.password.value !== form.elements.confirmacionPassword.value) {
        showMessage('Las contraseñas no coinciden.');
        form.elements.confirmacionPassword.focus();
        return;
    }
    setBusy(form, true, 'Creando cuenta');
    try {
        await authRequest('/register', {
            method: 'POST',
            body: JSON.stringify({
                nombre: form.elements.nombre.value.trim(),
                apellidos: form.elements.apellidos.value.trim(),
                username: form.elements.username.value.trim(),
                email: form.elements.email.value.trim(),
                password: form.elements.password.value,
                confirmacionPassword: form.elements.confirmacionPassword.value
            })
        });
        window.location.assign(`${contextPath}/login.html?registro=correcto`);
    } catch (error) {
        showMessage(error.message);
    } finally {
        setBusy(form, false);
    }
}

initializeAuth();