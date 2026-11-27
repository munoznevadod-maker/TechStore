SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS categorias (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    nombre VARCHAR(100) NOT NULL UNIQUE,
    descripcion VARCHAR(500)
);

CREATE TABLE IF NOT EXISTS proveedores (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    nombre VARCHAR(120) NOT NULL UNIQUE,
    contacto VARCHAR(120),
    email VARCHAR(160),
    telefono VARCHAR(30),
    direccion VARCHAR(250)
);

CREATE TABLE IF NOT EXISTS productos (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    codigo VARCHAR(40) NOT NULL UNIQUE,
    nombre VARCHAR(160) NOT NULL,
    descripcion VARCHAR(1000),
    precio DECIMAL(10, 2) NOT NULL,
    stock INT NOT NULL DEFAULT 0,
    categoria_id BIGINT NOT NULL,
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_productos_precio CHECK (precio >= 0),
    CONSTRAINT chk_productos_stock CHECK (stock >= 0),
    CONSTRAINT fk_productos_categoria FOREIGN KEY (categoria_id)
        REFERENCES categorias(id) ON UPDATE CASCADE ON DELETE RESTRICT
);

CREATE TABLE IF NOT EXISTS producto_proveedor (
    producto_id BIGINT NOT NULL,
    proveedor_id BIGINT NOT NULL,
    PRIMARY KEY (producto_id, proveedor_id),
    CONSTRAINT fk_producto_proveedor_producto FOREIGN KEY (producto_id)
        REFERENCES productos(id) ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_producto_proveedor_proveedor FOREIGN KEY (proveedor_id)
        REFERENCES proveedores(id) ON UPDATE CASCADE ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS usuarios (
    id_usuario BIGINT NOT NULL AUTO_INCREMENT,
    nombre VARCHAR(80) NOT NULL,
    apellidos VARCHAR(120) NOT NULL,
    username VARCHAR(30) NOT NULL,
    email VARCHAR(160) NOT NULL,
    password_hash VARCHAR(60) NOT NULL,
    rol ENUM('ADMIN', 'USUARIO') NOT NULL DEFAULT 'USUARIO',
    fecha_registro TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id_usuario),
    CONSTRAINT uq_usuarios_username UNIQUE (username),
    CONSTRAINT uq_usuarios_email UNIQUE (email)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO categorias (nombre, descripcion) VALUES
    ('Ordenadores', 'Equipos de sobremesa y estaciones de trabajo'),
    ('Portátiles', 'Ordenadores portátiles y ultrabooks'),
    ('Monitores', 'Pantallas y monitores'),
    ('Periféricos', 'Teclados y ratones'),
    ('Componentes', 'Componentes internos de ordenador'),
    ('Audio', 'Auriculares y dispositivos de audio')
ON DUPLICATE KEY UPDATE descripcion = VALUES(descripcion);

INSERT INTO proveedores (nombre, contacto, email, telefono, direccion) VALUES
    ('Distribuciones Norte', 'Ana Pérez', 'ventas@norte.example', '+34 910 000 001', 'Madrid'),
    ('Tech Mayorista', 'Luis Gómez', 'pedidos@techmayorista.example', '+34 910 000 002', 'Valencia'),
    ('Componentes Global', 'Marta Ruiz', 'info@componentesglobal.example', '+34 910 000 003', 'Barcelona')
ON DUPLICATE KEY UPDATE nombre = VALUES(nombre);

INSERT INTO productos (codigo, nombre, descripcion, precio, stock, categoria_id) VALUES
    ('PC-001', 'TechStore Basic', 'Ordenador de sobremesa para uso diario', 649.99, 12, (SELECT id FROM categorias WHERE nombre = 'Ordenadores')),
    ('PC-002', 'TechStore Pro', 'Ordenador de sobremesa para trabajo profesional', 1199.00, 5, (SELECT id FROM categorias WHERE nombre = 'Ordenadores')),
    ('PORT-001', 'Ultrabook 14', 'Portátil ligero con pantalla de 14 pulgadas', 899.90, 8, (SELECT id FROM categorias WHERE nombre = 'Portátiles')),
    ('PORT-002', 'Gaming 16', 'Portátil para videojuegos con gráfica dedicada', 1599.00, 4, (SELECT id FROM categorias WHERE nombre = 'Portátiles')),
    ('MON-001', 'Monitor IPS 24', 'Monitor IPS Full HD de 24 pulgadas', 149.95, 20, (SELECT id FROM categorias WHERE nombre = 'Monitores')),
    ('MON-002', 'Monitor 4K 27', 'Monitor 4K de 27 pulgadas', 329.00, 7, (SELECT id FROM categorias WHERE nombre = 'Monitores')),
    ('TEC-001', 'Teclado mecánico', 'Teclado mecánico con distribución española', 79.99, 25, (SELECT id FROM categorias WHERE nombre = 'Periféricos')),
    ('RAT-001', 'Ratón inalámbrico', 'Ratón óptico inalámbrico', 24.50, 30, (SELECT id FROM categorias WHERE nombre = 'Periféricos')),
    ('GPU-001', 'GeForce RTX 4060', 'Tarjeta gráfica de 8 GB', 349.00, 6, (SELECT id FROM categorias WHERE nombre = 'Componentes')),
    ('GPU-002', 'Radeon RX 7600', 'Tarjeta gráfica de 8 GB', 299.00, 9, (SELECT id FROM categorias WHERE nombre = 'Componentes')),
    ('AUD-001', 'Auriculares estéreo', 'Auriculares con micrófono integrado', 39.99, 18, (SELECT id FROM categorias WHERE nombre = 'Audio'))
ON DUPLICATE KEY UPDATE nombre = VALUES(nombre);

INSERT IGNORE INTO producto_proveedor (producto_id, proveedor_id)
SELECT p.id, pr.id FROM productos p CROSS JOIN proveedores pr
WHERE (p.codigo IN ('PC-001', 'PORT-001', 'MON-001') AND pr.nombre = 'Distribuciones Norte')
   OR (p.codigo IN ('PC-002', 'PORT-002', 'GPU-001') AND pr.nombre = 'Tech Mayorista')
   OR (p.codigo IN ('TEC-001', 'RAT-001', 'GPU-002', 'AUD-001', 'MON-002') AND pr.nombre = 'Componentes Global');