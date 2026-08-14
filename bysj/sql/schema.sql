CREATE DATABASE IF NOT EXISTS `root` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `root`;

DROP TABLE IF EXISTS `order`;
DROP TABLE IF EXISTS `notice`;
DROP TABLE IF EXISTS `service`;
DROP TABLE IF EXISTS `user`;

CREATE TABLE `user` (
  `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
  `username` VARCHAR(50) NOT NULL UNIQUE,
  `password` VARCHAR(100) NOT NULL,
  `role` VARCHAR(20) NOT NULL COMMENT 'customer/admin',
  `phone` VARCHAR(20),
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `service` (
  `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL,
  `price` DECIMAL(10,2) NOT NULL,
  `description` VARCHAR(255)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `order` (
  `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `service_id` BIGINT NOT NULL,
  `status` VARCHAR(30) NOT NULL COMMENT 'pending/washing/wait_pickup/completed',
  `total_price` DECIMAL(10,2) NOT NULL,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT `fk_order_user` FOREIGN KEY (`user_id`) REFERENCES `user`(`id`),
  CONSTRAINT `fk_order_service` FOREIGN KEY (`service_id`) REFERENCES `service`(`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `notice` (
  `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
  `title` VARCHAR(100) NOT NULL,
  `type` VARCHAR(30),
  `summary` VARCHAR(255) NOT NULL,
  `content` TEXT NOT NULL,
  `publish_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO `user` (`username`, `password`, `role`, `phone`) VALUES
('admin', '123456', 'admin', '13800000000'),
('customer1', '123456', 'customer', '13900000000');

INSERT INTO `service` (`name`, `price`, `description`) VALUES
('普通洗衣', 15.00, '日常衣物清洗，24小时可取'),
('加急洗衣', 25.00, '优先处理，8小时内可取'),
('羽绒服护理', 45.00, '专业羽绒服清洗与蓬松护理');

INSERT INTO `notice` (`title`, `type`, `summary`, `content`, `publish_time`) VALUES
('系统维护通知', '系统公告', '本周六凌晨进行系统升级，期间服务短时不可用。', '为提升系统稳定性，平台将于本周六 02:00-03:00 进行维护升级。维护期间无法下单和查看订单，请提前安排取送时间。', NOW()),
('春季优惠活动', '活动通知', '普通洗衣满 3 单立减 10 元，活动持续到月底。', '活动期间每位用户累计完成 3 单普通洗衣即可获得 10 元优惠券，优惠券将在次日自动发放到账户。', NOW());
