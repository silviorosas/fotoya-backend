-- ========================================================
-- Schema DDL para FotoYa (MySQL 8.0+)
-- ========================================================

CREATE DATABASE IF NOT EXISTS fotoya_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE fotoya_db;

CREATE TABLE IF NOT EXISTS albums (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(150) NOT NULL,
    description TEXT,
    photographer_name VARCHAR(100) NOT NULL,
    access_code VARCHAR(100) NOT NULL UNIQUE,
    default_photo_price DECIMAL(10,2),
    cover_photo_url VARCHAR(750),
    created_at DATETIME NOT NULL,
    updated_at DATETIME,
    INDEX idx_album_access_code (access_code),
    INDEX idx_album_photographer (photographer_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS photos (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(150) NOT NULL,
    description TEXT,
    photographer_name VARCHAR(100),
    original_url VARCHAR(500) NOT NULL,
    watermarked_url VARCHAR(750) NOT NULL,
    cloudinary_public_id VARCHAR(250) NOT NULL,
    price DECIMAL(10,2),
    album_id BIGINT,
    file_size_bytes BIGINT,
    content_type VARCHAR(50),
    image_format VARCHAR(20),
    width INT,
    height INT,
    created_at DATETIME NOT NULL,
    updated_at DATETIME,
    INDEX idx_photographer (photographer_name),
    INDEX idx_created_at (created_at DESC),
    INDEX idx_photo_album (album_id),
    CONSTRAINT fk_photo_album FOREIGN KEY (album_id) REFERENCES albums(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS orders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_number VARCHAR(64) NOT NULL UNIQUE,
    buyer_email VARCHAR(150) NOT NULL,
    buyer_name VARCHAR(100),
    total_amount DECIMAL(10,2) NOT NULL,
    status VARCHAR(20) NOT NULL,
    mp_preference_id VARCHAR(100),
    mp_payment_id VARCHAR(100),
    download_token VARCHAR(64) UNIQUE,
    download_expires_at DATETIME,
    created_at DATETIME NOT NULL,
    updated_at DATETIME,
    INDEX idx_order_number (order_number),
    INDEX idx_order_buyer_email (buyer_email),
    INDEX idx_order_status (status),
    INDEX idx_order_download_token (download_token)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS order_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    photo_id BIGINT NOT NULL,
    photo_title VARCHAR(150) NOT NULL,
    unit_price DECIMAL(10,2) NOT NULL,
    CONSTRAINT fk_order_item_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    CONSTRAINT fk_order_item_photo FOREIGN KEY (photo_id) REFERENCES photos(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
