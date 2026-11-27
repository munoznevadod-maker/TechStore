'use strict';

const contextPath = window.location.pathname
    .replace(/\/index\.html$/i, '')
    .replace(/\/$/, '');
const apiBase = `${contextPath}/api`;
const currencyFormatter = new Intl.NumberFormat('es-ES', { style: 'currency', currency: 'EUR' });
const dateFormatter = new Intl.DateTimeFormat('es-ES', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
let productSearchSequence = 0;
const state = {
    user: null,
    csrfToken: '',
    products: [],
    filteredProducts: [],
    categories: [],
    suppliers: [],
    loading: { products: true, categories: true, suppliers: true },
    errors: { products: null, categories: null, suppliers: null }
};

const productImages = {
    portatiles: 'assets/laptop.svg',
    ordenadores: 'assets/desktop.svg',
    monitores: 'assets/monitor.svg',
    perifericos: 'assets/peripherals.svg',
    componentes: 'assets/components.svg',
    audio: 'assets/audio.svg'
};

function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, character => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    })[character]);
}

function formatPrice(value) {
    return currencyFormatter.format(Number(value) || 0);
}

function showToast(message, type = 'success') {
    const region = document.getElementById('toast-region');
    const toast = document.createElement('div');
    toast.className = `toast${type === 'error' ? ' is-error' : type === 'warning' ? ' is-warning' : ''}`;
    toast.textContent = message;
    region.append(toast);
    window.setTimeout(() => toast.remove(), 4800);
}

async function request(endpoint, options = {}) {
    const headers = new Headers(options.headers || {});
    headers.set('Accept', 'application/json');
    if (options.body) {
        headers.set('Content-Type', 'application/json; charset=UTF-8');
    }
    const method = (options.method || 'GET').toUpperCase();
    if (!['GET', 'HEAD', 'OPTIONS'].includes(method) && state.csrfToken) {
        headers.set('X-CSRF-Token', state.csrfToken);
    }
    let response;
    try {
        response = await fetch(`${apiBase}/${endpoint}`, { ...options, headers, credentials: 'same-origin' });
    } catch (error) {
        throw new Error('No se pudo conectar con la API. Comprueba que el servidor y la base de datos estén disponibles.');
    }

    const responseText = await response.text();
    let body = null;
    if (responseText) {
        try {
            body = JSON.parse(responseText);
        } catch (error) {
            body = null;
        }
    }
    if (!response.ok) {
        if (response.status === 401) window.location.replace(`${contextPath}/login.html`);
        throw new Error(body?.error || `La solicitud no se completó (HTTP ${response.status}).`);
    }
    return body;
}

function categoryName(categoryId) {
    return state.categories.find(category => category.id === categoryId)?.nombre || 'Sin categoría';
}

function productImage(product) {
    const category = categoryName(product.categoriaId).toLocaleLowerCase('es');
    const text = `${category} ${product.nombre || ''} ${product.codigo || ''}`.toLocaleLowerCase('es');
    if (/port[aá]til|ultrabook|laptop/.test(text)) return productImages.portatiles;
    if (/monitor|pantalla/.test(text)) return productImages.monitores;
    if (/perif|teclado|rat[oó]n/.test(text)) return productImages.perifericos;
    if (/component|gr[aá]fica|gpu/.test(text)) return productImages.componentes;
    if (/audio|auricular|headset/.test(text)) return productImages.audio;
    return productImages.ordenadores;
}

function productAlt(product) {
    return `Ilustración local de ${product.nombre}`;
}

function availability(stock) {
    if (stock <= 0) return { text: 'Agotado', className: 'is-out', chip: 'is-out' };
    if (stock <= 5) return { text: 'Stock bajo', className: 'is-low', chip: '' };
    return { text: 'Disponible', className: 'is-ok', chip: '' };
}

function setConnectionStatus(status, label) {
    const dot = document.getElementById('connection-dot');
    dot.classList.toggle('is-online', status === 'online');
    dot.classList.toggle('is-error', status === 'error');
    document.getElementById('connection-label').textContent = label;
}

async function loadData({ notify = true } = {}) {
    const admin = state.user?.rol === 'ADMIN';
    state.loading = { products: true, categories: true, suppliers: admin };
    state.errors = { products: null, categories: null, suppliers: null };
    if (!admin) state.suppliers = [];
    renderAll();
    const resources = [
        ['products', 'productos'],
        ['categories', 'categorias']
    ];
    if (admin) resources.push(['suppliers', 'proveedores']);
    const results = await Promise.allSettled(resources.map(([, endpoint]) => request(endpoint)));
    const failures = [];
    results.forEach((result, index) => {
        const [key] = resources[index];
        state.loading[key] = false;
        if (result.status === 'fulfilled') {
            if (key === 'products') {
                state.products = Array.isArray(result.value) ? result.value : [];
                state.filteredProducts = [...state.products];
            } else if (key === 'categories') {
                state.categories = Array.isArray(result.value) ? result.value : [];
            } else {
                state.suppliers = Array.isArray(result.value) ? result.value : [];
            }
        } else {
            state.errors[key] = result.reason.message;
            failures.push(result.reason.message);
        }
    });
    renderAll();
    if (failures.length === 0) {
        setConnectionStatus('online', 'API conectada');
    } else {
        setConnectionStatus('error', 'API no disponible');
        if (notify) showToast(failures[0], 'error');
    }
}

function setPage(pageName) {
    const pageNames = {
        inicio: 'Inicio', productos: 'Productos', categorias: 'Categorías',
        proveedores: 'Proveedores', inventario: 'Inventario'
    };
    if (!pageNames[pageName]) return;
    if (state.user?.rol !== 'ADMIN' && ['categorias', 'proveedores'].includes(pageName)) {
        pageName = 'productos';
    }
    document.querySelectorAll('[data-page]').forEach(page => {
        const active = page.dataset.page === pageName;
        page.classList.toggle('is-visible', active);
        page.hidden = !active;
    });
    document.querySelectorAll('[data-page-link]').forEach(link => {
        const active = link.dataset.pageLink === pageName;
        link.classList.toggle('is-active', active);
        if (active) link.setAttribute('aria-current', 'page');
        else link.removeAttribute('aria-current');
    });
    document.getElementById('page-heading').textContent = pageNames[pageName];
    history.replaceState(null, '', `#${pageName}`);
    if (pageName === 'inventario') renderInventory();
}

function emptyState(title, message) {
    return `<div class="empty-state"><strong>${escapeHtml(title)}</strong><p>${escapeHtml(message)}</p></div>`;
}

function renderAll() {
    renderDashboard();
    renderProducts();
    renderCategories();
    renderSuppliers();
    renderInventory();
    renderFormOptions();
}

function renderDashboard() {
    document.getElementById('stat-products').textContent = state.loading.products ? '…' : state.errors.products ? '!' : state.products.length;
    document.getElementById('stat-categories').textContent = state.loading.categories ? '…' : state.errors.categories ? '!' : state.categories.length;
    document.getElementById('stat-suppliers').textContent = state.loading.suppliers ? '…' : state.errors.suppliers ? '!' : state.suppliers.length;
    const lowStock = state.products.filter(product => product.stock <= 5);
    document.getElementById('stat-low-stock').textContent = state.loading.products ? '…' : state.errors.products ? '!' : lowStock.length;

    const lowStockList = document.getElementById('low-stock-list');
    if (state.loading.products) {
        lowStockList.innerHTML = '<div class="inline-loading"><span class="spinner"></span> Cargando inventario…</div>';
    } else if (state.errors.products) {
        lowStockList.innerHTML = emptyState('Inventario no disponible', 'No se pudieron consultar los productos en la API.');
    } else if (lowStock.length === 0) {
        lowStockList.innerHTML = emptyState('Todo en orden', 'No hay productos con cinco unidades o menos.');
    } else {
        lowStockList.innerHTML = lowStock.slice(0, 4).map(product => {
            const stock = availability(product.stock);
            return `<div class="low-stock-item"><div><strong>${escapeHtml(product.nombre)}</strong><small>${escapeHtml(product.codigo)} · ${escapeHtml(categoryName(product.categoriaId))}</small></div><span class="stock-chip ${stock.chip}">${product.stock === 0 ? 'Agotado' : `${product.stock} uds.`}</span></div>`;
        }).join('');
    }

    const summary = document.getElementById('category-summary');
    if (state.loading.products || state.loading.categories) {
        summary.innerHTML = '<div class="inline-loading"><span class="spinner"></span> Cargando categorías…</div>';
    } else if (state.errors.products || state.errors.categories) {
        summary.innerHTML = emptyState('Datos no disponibles', 'No se pudo cargar el resumen de categorías desde la API.');
    } else if (state.categories.length === 0) {
        summary.innerHTML = emptyState('Sin categorías', 'Añade categorías para organizar tus productos.');
    } else {
        const counts = state.categories.map(category => ({
            category,
            count: state.products.filter(product => product.categoriaId === category.id).length
        }));
        const max = Math.max(1, ...counts.map(item => item.count));
        summary.innerHTML = counts.slice(0, 5).map(({ category, count }) => `<div class="summary-row"><span>${escapeHtml(category.nombre)}</span><div class="summary-track"><div class="summary-fill" style="width:${Math.round(count / max * 100)}%"></div></div><span class="summary-value">${count}</span></div>`).join('');
    }
}

function renderProducts() {
    const grid = document.getElementById('product-grid');
    const count = document.getElementById('product-count');
    count.textContent = `${state.filteredProducts.length} ${state.filteredProducts.length === 1 ? 'producto' : 'productos'}`;
    if (state.loading.products) {
        grid.innerHTML = '<div class="inline-loading"><span class="spinner"></span> Cargando productos…</div>';
        return;
    }
    if (state.errors.products) {
        grid.innerHTML = emptyState('No se pudo cargar el catálogo', 'Comprueba la conexión con la API e inténtalo de nuevo.');
        return;
    }
    if (state.filteredProducts.length === 0) {
        grid.innerHTML = emptyState('No hay productos para mostrar', 'Prueba con otros términos o añade un producto al catálogo.');
        return;
    }
    grid.innerHTML = state.filteredProducts.map(product => {
        const stock = availability(product.stock);
        const actions = state.user?.rol === 'ADMIN'
            ? `<div class="product-card-actions"><button class="small-action" type="button" data-edit-product="${product.id}">Editar</button><button class="small-action danger" type="button" data-delete-product="${product.id}">Eliminar</button></div>`
            : '';
        return `<article class="product-card">
            <div class="product-visual"><img src="${productImage(product)}" alt="${escapeHtml(productAlt(product))}" loading="lazy"><span class="product-code">${escapeHtml(product.codigo)}</span></div>
            <div class="product-card-content"><span class="product-category-label">${escapeHtml(categoryName(product.categoriaId))}</span><h3 title="${escapeHtml(product.nombre)}">${escapeHtml(product.nombre)}</h3><p class="product-description">${escapeHtml(product.descripcion || 'Sin descripción disponible.')}</p>
                <div class="product-meta"><strong class="product-price">${formatPrice(product.precio)}</strong><span class="product-stock">${product.stock === 0 ? 'Agotado' : `${product.stock} uds. · ${stock.text}`}</span></div>
                ${actions}
            </div>
        </article>`;
    }).join('');
}

function categorySymbol(name) {
    const normalized = name.toLocaleLowerCase('es');
    if (/port[aá]til|ordenador|pc/.test(normalized)) return '▣';
    if (/monitor|pantalla/.test(normalized)) return '▤';
    if (/perif|teclado|rat[oó]n/.test(normalized)) return '⌘';
    if (/component|gr[aá]fica/.test(normalized)) return '◈';
    if (/audio|auricular/.test(normalized)) return '♫';
    return '▦';
}

function renderCategories() {
    const grid = document.getElementById('category-grid');
    if (state.loading.categories || state.loading.products) {
        grid.innerHTML = '<div class="inline-loading"><span class="spinner"></span> Cargando categorías…</div>';
        return;
    }
    if (state.errors.categories || state.errors.products) {
        grid.innerHTML = emptyState('No se pudieron cargar las categorías', 'Comprueba la conexión con la API e inténtalo de nuevo.');
        return;
    }
    if (state.categories.length === 0) {
        grid.innerHTML = emptyState('Aún no hay categorías', 'Añade una categoría para organizar tus productos.');
        return;
    }
    grid.innerHTML = state.categories.map(category => {
        const total = state.products.filter(product => product.categoriaId === category.id).length;
        const actions = state.user?.rol === 'ADMIN'
            ? `<div class="card-actions"><button class="icon-button" type="button" data-edit-category="${category.id}" aria-label="Editar ${escapeHtml(category.nombre)}">✎</button><button class="icon-button danger" type="button" data-delete-category="${category.id}" aria-label="Eliminar ${escapeHtml(category.nombre)}">×</button></div>`
            : '';
        return `<article class="category-card"><div class="category-card-top"><span class="category-icon" aria-hidden="true">${categorySymbol(category.nombre)}</span>${actions}</div><h2>${escapeHtml(category.nombre)}</h2><p>${escapeHtml(category.descripcion || 'Sin descripción.')}</p><span class="category-product-count">${total} ${total === 1 ? 'producto' : 'productos'}</span></article>`;
    }).join('');
}

function renderSuppliers() {
    const grid = document.getElementById('supplier-grid');
    if (state.loading.suppliers || state.loading.products) {
        grid.innerHTML = '<div class="inline-loading"><span class="spinner"></span> Cargando proveedores…</div>';
        return;
    }
    if (state.errors.suppliers || state.errors.products) {
        grid.innerHTML = emptyState('No se pudieron cargar los proveedores', 'Comprueba la conexión con la API e inténtalo de nuevo.');
        return;
    }
    if (state.suppliers.length === 0) {
        grid.innerHTML = emptyState('Aún no hay proveedores', 'Añade un proveedor para asignarlo a tus productos.');
        return;
    }
    grid.innerHTML = state.suppliers.map(supplier => {
        const associatedProducts = state.products.filter(product => (product.proveedorIds || []).includes(supplier.id));
        const email = supplier.email ? `<p class="supplier-detail"><svg viewBox="0 0 24 24" aria-hidden="true"><rect x="3" y="5" width="18" height="14" rx="2"/><path d="m3 7 9 6 9-6"/></svg><a href="mailto:${escapeHtml(supplier.email)}">${escapeHtml(supplier.email)}</a></p>` : '';
        const phone = supplier.telefono ? `<p class="supplier-detail"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 4h4l2 5-3 2a16 16 0 0 0 5 5l2-3 5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2Z"/></svg><a href="tel:${escapeHtml(supplier.telefono)}">${escapeHtml(supplier.telefono)}</a></p>` : '';
        return `<article class="supplier-card"><div class="supplier-card-top"><span class="supplier-icon" aria-hidden="true">♧</span><div class="card-actions"><button class="icon-button" type="button" data-edit-supplier="${supplier.id}" aria-label="Editar ${escapeHtml(supplier.nombre)}">✎</button><button class="icon-button danger" type="button" data-delete-supplier="${supplier.id}" aria-label="Eliminar ${escapeHtml(supplier.nombre)}">×</button></div></div><h2>${escapeHtml(supplier.nombre)}</h2>${supplier.contacto ? `<p>Contacto: ${escapeHtml(supplier.contacto)}</p>` : ''}${email}${phone}${supplier.direccion ? `<p class="supplier-detail">⌖ ${escapeHtml(supplier.direccion)}</p>` : ''}<p class="supplier-relations">${associatedProducts.length} ${associatedProducts.length === 1 ? 'producto asociado' : 'productos asociados'}</p></article>`;
    }).join('');
}

function renderInventory() {
    const body = document.getElementById('inventory-body');
    const search = document.getElementById('inventory-search')?.value.trim().toLocaleLowerCase('es') || '';
    const products = state.products.filter(product => `${product.nombre} ${product.codigo} ${categoryName(product.categoriaId)}`.toLocaleLowerCase('es').includes(search));
    document.getElementById('inventory-count').textContent = `${products.length} ${products.length === 1 ? 'producto' : 'productos'}`;
    if (state.loading.products || state.loading.categories) {
        body.innerHTML = '<tr><td colspan="6"><div class="inline-loading"><span class="spinner"></span> Cargando inventario…</div></td></tr>';
        return;
    }
    if (state.errors.products || state.errors.categories) {
        body.innerHTML = `<tr><td colspan="6">${emptyState('Inventario no disponible', 'Comprueba la conexión con la API e inténtalo de nuevo.')}</td></tr>`;
        return;
    }
    if (products.length === 0) {
        body.innerHTML = `<tr><td colspan="6">${emptyState('No hay productos', search ? 'No se encontraron coincidencias.' : 'Añade productos para gestionar las existencias.')}</td></tr>`;
        return;
    }
    body.innerHTML = products.map(product => {
        const stock = availability(product.stock);
        const stockControl = state.user?.rol === 'ADMIN'
            ? `<form class="stock-form" data-stock-form="${product.id}" aria-label="Actualizar stock de ${escapeHtml(product.nombre)}"><label class="visually-hidden" for="stock-${product.id}">Nuevo stock de ${escapeHtml(product.nombre)}</label><input class="stock-input" id="stock-${product.id}" name="stock" type="number" min="0" max="2147483647" step="1" required value="${product.stock}"><button class="stock-save" type="submit">Actualizar</button></form>`
            : '<span class="read-only-stock">Consulta</span>';
        return `<tr><td><div class="table-product"><img src="${productImage(product)}" alt="" loading="lazy"><div><strong>${escapeHtml(product.nombre)}</strong><small>${escapeHtml(product.codigo)}</small></div></div></td><td>${escapeHtml(categoryName(product.categoriaId))}</td><td>${formatPrice(product.precio)}</td><td><span class="availability ${stock.className}"><i class="status-dot ${stock.className === 'is-ok' ? 'status-ok' : stock.className === 'is-low' ? 'status-low' : 'status-out'}"></i>${stock.text}</span></td><td>${product.stock}</td><td>${stockControl}</td></tr>`;
    }).join('');
}

function renderFormOptions() {
    const filter = document.getElementById('product-category-filter');
    const selectedFilter = filter.value;
    filter.innerHTML = `<option value="">Todas las categorías</option>${state.categories.map(category => `<option value="${category.id}">${escapeHtml(category.nombre)}</option>`).join('')}`;
    if (state.categories.some(category => String(category.id) === selectedFilter)) filter.value = selectedFilter;

    const categorySelect = document.querySelector('#product-form select[name="categoriaId"]');
    const selectedCategory = categorySelect.value;
    categorySelect.innerHTML = `<option value="">Selecciona una categoría</option>${state.categories.map(category => `<option value="${category.id}">${escapeHtml(category.nombre)}</option>`).join('')}`;
    if (state.categories.some(category => String(category.id) === selectedCategory)) categorySelect.value = selectedCategory;

    const providers = document.getElementById('product-provider-options');
    providers.innerHTML = state.suppliers.length === 0
        ? '<span class="field-hint">No hay proveedores registrados.</span>'
        : state.suppliers.map(supplier => `<label class="checkbox-option"><input type="checkbox" name="proveedorIds" value="${supplier.id}"><span>${escapeHtml(supplier.nombre)}</span></label>`).join('');
}

async function searchProducts() {
    const searchSequence = ++productSearchSequence;
    const params = new URLSearchParams();
    const query = document.getElementById('product-search').value.trim();
    const categoryId = document.getElementById('product-category-filter').value;
    if (query) params.set('q', query);
    if (categoryId) params.set('categoriaId', categoryId);
    const queryString = params.toString();
    const grid = document.getElementById('product-grid');
    grid.innerHTML = '<div class="inline-loading"><span class="spinner"></span> Buscando productos…</div>';
    try {
        const products = await request(`productos${queryString ? `?${queryString}` : ''}`);
        if (searchSequence !== productSearchSequence) return;
        state.filteredProducts = Array.isArray(products) ? products : [];
        state.errors.products = null;
        renderProducts();
    } catch (error) {
        if (searchSequence !== productSearchSequence) return;
        showToast(error.message, 'error');
        grid.innerHTML = emptyState('No se pudo realizar la búsqueda', 'Revisa la conexión con la API e inténtalo de nuevo.');
    }
}

function debounce(callback, delay) {
    let timer;
    return (...args) => {
        window.clearTimeout(timer);
        timer = window.setTimeout(() => callback(...args), delay);
    };
}

function openProductDialog(product = null) {
    if (state.categories.length === 0) {
        showToast('Crea al menos una categoría antes de añadir productos.', 'warning');
        return;
    }
    const form = document.getElementById('product-form');
    form.reset();
    renderFormOptions();
    form.elements.id.value = product?.id || '';
    form.elements.codigo.value = product?.codigo || '';
    form.elements.nombre.value = product?.nombre || '';
    form.elements.descripcion.value = product?.descripcion || '';
    form.elements.precio.value = product?.precio ?? '';
    form.elements.stock.value = product?.stock ?? 0;
    form.elements.categoriaId.value = product?.categoriaId || '';
    const providerIds = product?.proveedorIds || [];
    form.querySelectorAll('input[name="proveedorIds"]').forEach(input => {
        input.checked = providerIds.includes(Number(input.value));
    });
    document.getElementById('product-dialog-title').textContent = product ? 'Editar producto' : 'Añadir producto';
    document.getElementById('save-product-button').textContent = product ? 'Guardar cambios' : 'Guardar producto';
    document.getElementById('product-dialog').showModal();
}

function openCategoryDialog(category = null) {
    const form = document.getElementById('category-form');
    form.reset();
    form.elements.id.value = category?.id || '';
    form.elements.nombre.value = category?.nombre || '';
    form.elements.descripcion.value = category?.descripcion || '';
    document.getElementById('category-dialog-title').textContent = category ? 'Editar categoría' : 'Añadir categoría';
    document.querySelector('#category-form button[type="submit"]').textContent = category ? 'Guardar cambios' : 'Guardar categoría';
    document.getElementById('category-dialog').showModal();
}

function openSupplierDialog(supplier = null) {
    const form = document.getElementById('supplier-form');
    form.reset();
    form.elements.id.value = supplier?.id || '';
    form.elements.nombre.value = supplier?.nombre || '';
    form.elements.contacto.value = supplier?.contacto || '';
    form.elements.email.value = supplier?.email || '';
    form.elements.telefono.value = supplier?.telefono || '';
    form.elements.direccion.value = supplier?.direccion || '';
    document.getElementById('supplier-dialog-title').textContent = supplier ? 'Editar proveedor' : 'Añadir proveedor';
    document.querySelector('#supplier-form button[type="submit"]').textContent = supplier ? 'Guardar cambios' : 'Guardar proveedor';
    document.getElementById('supplier-dialog').showModal();
}

function optionalValue(value) {
    const normalized = value.trim();
    return normalized || null;
}

async function saveProduct(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const id = form.elements.id.value;
    const payload = {
        codigo: form.elements.codigo.value.trim(),
        nombre: form.elements.nombre.value.trim(),
        descripcion: optionalValue(form.elements.descripcion.value),
        precio: Number(form.elements.precio.value),
        stock: Number(form.elements.stock.value),
        categoriaId: Number(form.elements.categoriaId.value),
        proveedorIds: [...form.querySelectorAll('input[name="proveedorIds"]:checked')].map(input => Number(input.value))
    };
    const button = document.getElementById('save-product-button');
    button.disabled = true;
    try {
        await request(`productos${id ? `/${id}` : ''}`, { method: id ? 'PUT' : 'POST', body: JSON.stringify(payload) });
        document.getElementById('product-dialog').close();
        showToast(id ? 'El producto se ha actualizado.' : 'El producto se ha añadido.');
        await loadData({ notify: false });
        document.getElementById('product-search').value = '';
        document.getElementById('product-category-filter').value = '';
        state.filteredProducts = [...state.products];
        renderProducts();
    } catch (error) {
        showToast(error.message, 'error');
    } finally {
        button.disabled = false;
    }
}

async function saveCategory(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const id = form.elements.id.value;
    const payload = { nombre: form.elements.nombre.value.trim(), descripcion: optionalValue(form.elements.descripcion.value) };
    const button = form.querySelector('button[type="submit"]');
    button.disabled = true;
    try {
        await request(`categorias${id ? `/${id}` : ''}`, { method: id ? 'PUT' : 'POST', body: JSON.stringify(payload) });
        document.getElementById('category-dialog').close();
        showToast(id ? 'La categoría se ha actualizado.' : 'La categoría se ha añadido.');
        await loadData({ notify: false });
    } catch (error) {
        showToast(error.message, 'error');
    } finally {
        button.disabled = false;
    }
}

async function saveSupplier(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const id = form.elements.id.value;
    const payload = {
        nombre: form.elements.nombre.value.trim(),
        contacto: optionalValue(form.elements.contacto.value),
        email: optionalValue(form.elements.email.value),
        telefono: optionalValue(form.elements.telefono.value),
        direccion: optionalValue(form.elements.direccion.value)
    };
    const button = form.querySelector('button[type="submit"]');
    button.disabled = true;
    try {
        await request(`proveedores${id ? `/${id}` : ''}`, { method: id ? 'PUT' : 'POST', body: JSON.stringify(payload) });
        document.getElementById('supplier-dialog').close();
        showToast(id ? 'El proveedor se ha actualizado.' : 'El proveedor se ha añadido.');
        await loadData({ notify: false });
    } catch (error) {
        showToast(error.message, 'error');
    } finally {
        button.disabled = false;
    }
}

async function deleteRecord(resource, record, label) {
    if (!window.confirm(`¿Seguro que quieres eliminar ${label} «${record.nombre}»? Esta acción no se puede deshacer.`)) return;
    try {
        await request(`${resource}/${record.id}`, { method: 'DELETE' });
        const messages = {
            producto: 'El producto se ha eliminado correctamente.',
            categoría: 'La categoría se ha eliminado correctamente.',
            proveedor: 'El proveedor se ha eliminado correctamente.'
        };
        showToast(messages[label]);
        await loadData({ notify: false });
    } catch (error) {
        showToast(error.message, 'error');
    }
}

async function updateStock(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const productId = Number(form.dataset.stockForm);
    const product = state.products.find(item => item.id === productId);
    const input = form.elements.stock;
    const stock = Number(input.value);
    if (!product || !Number.isInteger(stock) || stock < 0 || stock > 2147483647) {
        showToast('Indica una cantidad entera de stock válida.', 'error');
        return;
    }
    const button = form.querySelector('button');
    button.disabled = true;
    try {
        await request(`productos/${productId}`, {
            method: 'PUT',
            body: JSON.stringify({
                codigo: product.codigo,
                nombre: product.nombre,
                descripcion: product.descripcion,
                precio: Number(product.precio),
                stock,
                categoriaId: product.categoriaId,
                proveedorIds: product.proveedorIds || []
            })
        });
        showToast(`Stock actualizado para ${product.nombre}.`);
        await loadData({ notify: false });
    } catch (error) {
        showToast(error.message, 'error');
    } finally {
        button.disabled = false;
    }
}

function handleClick(event) {
    if (!event.target.closest('.profile-menu')) {
        document.getElementById('profile-dropdown').hidden = true;
        document.getElementById('profile-trigger').setAttribute('aria-expanded', 'false');
    }
    if (event.target.closest('#profile-trigger')) {
        const dropdown = document.getElementById('profile-dropdown');
        dropdown.hidden = !dropdown.hidden;
        document.getElementById('profile-trigger').setAttribute('aria-expanded', String(!dropdown.hidden));
        return;
    }
    if (event.target.closest('#logout-button')) {
        cerrarSesion();
        return;
    }
    const nav = event.target.closest('[data-page-link], [data-nav-link], [data-open-page]');
    if (nav) {
        if (nav.matches('a')) event.preventDefault();
        setPage(nav.dataset.pageLink || nav.dataset.navLink || nav.dataset.openPage);
        return;
    }
    if (event.target.closest('#add-product-button')) openProductDialog();
    if (event.target.closest('#add-category-button')) openCategoryDialog();
    if (event.target.closest('#add-supplier-button')) openSupplierDialog();
    const closeButton = event.target.closest('[data-close-dialog]');
    if (closeButton) document.getElementById(closeButton.dataset.closeDialog).close();

    const editProductButton = event.target.closest('[data-edit-product]');
    if (editProductButton) {
        const product = state.products.find(item => item.id === Number(editProductButton.dataset.editProduct));
        if (product) openProductDialog(product);
    }
    const deleteProductButton = event.target.closest('[data-delete-product]');
    if (deleteProductButton) {
        const product = state.products.find(item => item.id === Number(deleteProductButton.dataset.deleteProduct));
        if (product) deleteRecord('productos', product, 'producto');
    }
    const editCategoryButton = event.target.closest('[data-edit-category]');
    if (editCategoryButton) {
        const category = state.categories.find(item => item.id === Number(editCategoryButton.dataset.editCategory));
        if (category) openCategoryDialog(category);
    }
    const deleteCategoryButton = event.target.closest('[data-delete-category]');
    if (deleteCategoryButton) {
        const category = state.categories.find(item => item.id === Number(deleteCategoryButton.dataset.deleteCategory));
        if (category) deleteRecord('categorias', category, 'categoría');
    }
    const editSupplierButton = event.target.closest('[data-edit-supplier]');
    if (editSupplierButton) {
        const supplier = state.suppliers.find(item => item.id === Number(editSupplierButton.dataset.editSupplier));
        if (supplier) openSupplierDialog(supplier);
    }
    const deleteSupplierButton = event.target.closest('[data-delete-supplier]');
    if (deleteSupplierButton) {
        const supplier = state.suppliers.find(item => item.id === Number(deleteSupplierButton.dataset.deleteSupplier));
        if (supplier) deleteRecord('proveedores', supplier, 'proveedor');
    }
}

function configurarPerfil() {
    const user = state.user;
    const nombreCompleto = `${user.nombre} ${user.apellidos}`.trim();
    const initials = `${user.nombre.charAt(0)}${user.apellidos.charAt(0)}`.toLocaleUpperCase('es');
    document.getElementById('profile-name').textContent = user.nombre;
    document.getElementById('profile-role').textContent = user.rol;
    document.getElementById('profile-avatar').textContent = initials;
    document.getElementById('profile-full-name').textContent = nombreCompleto;
    document.getElementById('profile-email').textContent = user.email;
}

async function cerrarSesion() {
    const button = document.getElementById('logout-button');
    button.disabled = true;
    try {
        await request('auth/logout', { method: 'POST' });
        window.location.replace(`${contextPath}/login.html`);
    } catch (error) {
        showToast(error.message, 'error');
        button.disabled = false;
    }
}

async function initialize() {
    document.getElementById('today-label').textContent = dateFormatter.format(new Date());
    document.getElementById('current-year').textContent = new Date().getFullYear();
    let session;
    try {
        session = await request('auth/session');
    } catch (error) {
        window.location.replace(`${contextPath}/login.html`);
        return;
    }
    state.user = session.usuario;
    state.csrfToken = session.csrfToken;
    const admin = state.user.rol === 'ADMIN';
    document.querySelectorAll('[data-admin-only]').forEach(element => { element.hidden = !admin; });
    configurarPerfil();
    document.addEventListener('click', handleClick);
    document.getElementById('product-form').addEventListener('submit', saveProduct);
    document.getElementById('category-form').addEventListener('submit', saveCategory);
    document.getElementById('supplier-form').addEventListener('submit', saveSupplier);
    document.getElementById('inventory-body').addEventListener('submit', event => {
        if (event.target.matches('[data-stock-form]')) updateStock(event);
    });
    document.getElementById('inventory-search').addEventListener('input', renderInventory);
    document.getElementById('product-search').addEventListener('input', debounce(searchProducts, 280));
    document.getElementById('product-category-filter').addEventListener('change', searchProducts);
    document.querySelectorAll('.form-dialog').forEach(dialog => {
        dialog.addEventListener('click', event => {
            if (event.target === dialog) dialog.close();
        });
    });
    const initialPage = window.location.hash.slice(1);
    setPage(document.querySelector(`[data-page="${initialPage}"]`) ? initialPage : 'inicio');
    await loadData();
}

initialize();