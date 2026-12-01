-- MySQL dump 10.13  Distrib 8.0.40, for Win64 (x86_64)
--
-- Host: localhost    Database: cv_dcms_db
-- ------------------------------------------------------
-- Server version	8.0.40

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `account_patient_profiles`
--

DROP TABLE IF EXISTS `account_patient_profiles`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `account_patient_profiles` (
  `access_id` bigint NOT NULL AUTO_INCREMENT,
  `access_type` enum('DEPENDENT','SELF') NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `account_id` bigint NOT NULL,
  `profile_id` bigint NOT NULL,
  PRIMARY KEY (`access_id`),
  UNIQUE KEY `uk_account_patient_profile` (`profile_id`),
  KEY `FKjl6p58ebhlugmdjkyib9hx4dj` (`account_id`),
  CONSTRAINT `FKjl6p58ebhlugmdjkyib9hx4dj` FOREIGN KEY (`account_id`) REFERENCES `users` (`user_id`),
  CONSTRAINT `FKngf3om2ekt2xg3fk5m20ll3ul` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`)
) ENGINE=InnoDB AUTO_INCREMENT=16 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `account_patient_profiles`
--

LOCK TABLES `account_patient_profiles` WRITE;
/*!40000 ALTER TABLE `account_patient_profiles` DISABLE KEYS */;
INSERT INTO `account_patient_profiles` VALUES (1,'DEPENDENT','2026-10-28 19:29:51',1,1),(2,'SELF','2026-10-28 19:29:51',8,2),(4,'DEPENDENT','2026-10-29 10:22:28',5,14),(5,'SELF','2026-11-02 19:26:19',203,15),(6,'SELF','2026-11-14 11:33:15',268,19),(7,'DEPENDENT','2026-11-20 13:43:52',5,20),(8,'DEPENDENT','2026-11-22 10:23:37',5,28),(9,'DEPENDENT','2026-11-25 16:29:44',5,29),(10,'DEPENDENT','2026-11-25 16:30:25',5,30),(11,'DEPENDENT','2026-11-25 23:08:18',5,31),(12,'DEPENDENT','2026-11-25 23:19:48',5,32),(13,'SELF','2026-11-28 16:32:45',287,33),(14,'SELF','2026-11-28 16:38:35',288,38),(15,'SELF','2026-11-28 21:44:28',289,42);
/*!40000 ALTER TABLE `account_patient_profiles` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `appointment_histories`
--

DROP TABLE IF EXISTS `appointment_histories`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `appointment_histories` (
  `history_id` bigint NOT NULL AUTO_INCREMENT,
  `action` varchar(30) NOT NULL,
  `actor_user_id` bigint DEFAULT NULL,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `new_value` varchar(500) DEFAULT NULL,
  `old_value` varchar(500) DEFAULT NULL,
  `reason` varchar(255) DEFAULT NULL,
  `appointment_id` bigint NOT NULL,
  PRIMARY KEY (`history_id`),
  KEY `idx_appt_history` (`appointment_id`,`created_at`),
  KEY `fk_appt_history_actor` (`actor_user_id`),
  CONSTRAINT `FK2f1si2ufo0w8pmhqwts1kpc1v` FOREIGN KEY (`appointment_id`) REFERENCES `appointments` (`appointment_id`),
  CONSTRAINT `fk_appt_history_actor` FOREIGN KEY (`actor_user_id`) REFERENCES `users` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=108 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `appointment_histories`
--

LOCK TABLES `appointment_histories` WRITE;
/*!40000 ALTER TABLE `appointment_histories` DISABLE KEYS */;
INSERT INTO `appointment_histories` VALUES (1,'CREATE',203,'2026-11-02 19:43:04.691424','2026-11-03|MORNING|doctor=8|status=PENDING',NULL,NULL,17),(2,'CHECK_IN',4,'2026-11-06 18:41:12.355673','2026-11-06|EVENING|doctor=8|status=CHECKED_IN','2026-11-06|EVENING|doctor=8|status=CONFIRMED','Check-in tiếp đón tại phòng khám',18),(3,'CHECK_IN',4,'2026-11-06 19:56:00.448667','2026-11-06|EVENING|doctor=8|status=CHECKED_IN','2026-11-06|EVENING|doctor=8|status=CONFIRMED','Check-in tiếp đón tại phòng khám',19),(4,'CREATE',4,'2026-11-08 15:02:00.716442','2026-11-08|AFTERNOON|doctor=null|time=15:15|status=CONFIRMED',NULL,NULL,20),(5,'CHECK_IN',4,'2026-11-08 15:02:11.808105','2026-11-08|AFTERNOON|doctor=none|status=CHECKED_IN','2026-11-08|AFTERNOON|doctor=none|status=CONFIRMED','Check-in tiếp đón tại phòng khám',20),(6,'CREATE',8,'2026-11-08 16:19:21.949338','2026-11-08|EVENING|doctor=null|time=null|status=PENDING',NULL,'Bệnh nhân đặt lịch trực tuyến nhanh qua Drawer trang chủ',21),(7,'COMPLETE',4,'2026-11-08 16:29:21.739040','2026-11-06|EVENING|doctor=8|status=COMPLETED','2026-11-06|EVENING|doctor=8|status=CHECKED_IN','Hoàn tất lịch hẹn theo lượt khám V45FD012E3DDA4B81',18),(8,'COMPLETE',4,'2026-11-08 16:33:01.835026','2026-11-06|EVENING|doctor=8|status=COMPLETED','2026-11-06|EVENING|doctor=8|status=CHECKED_IN','Hoàn tất lịch hẹn theo lượt khám VCB2FA649C2EA4CE2',19),(9,'CHECK_IN',4,'2026-11-08 20:43:17.601729','2026-11-08|EVENING|doctor=8|status=CHECKED_IN','2026-11-08|EVENING|doctor=8|status=CONFIRMED','Check-in tiếp đón tại phòng khám',23),(10,'NO_SHOW',NULL,'2026-11-08 20:45:00.015860','2026-11-06|EVENING|doctor=8|time=19:00|status=NO_SHOW','2026-11-06|EVENING|doctor=8|time=19:00|status=CONFIRMED','Tự động đánh dấu không đến sau khi buổi khám kết thúc',22),(11,'CREATE',161,'2026-11-08 22:07:12.288194','2026-11-08|EVENING|doctor=8|time=null|status=CONFIRMED',NULL,NULL,24),(12,'CONFIRM',161,'2026-11-08 22:07:39.750545','2026-11-08|EVENING|doctor=none|status=CONFIRMED','2026-11-08|EVENING|doctor=none|status=PENDING','Lễ tân xác nhận lịch khi bệnh nhân có mặt tại phòng khám',21),(13,'CHECK_IN',161,'2026-11-08 22:07:39.751532','2026-11-08|EVENING|doctor=none|status=CHECKED_IN','2026-11-08|EVENING|doctor=none|status=CONFIRMED','Tiếp đón và tạo lượt khám sau khi xác nhận',21),(14,'NO_SHOW',NULL,'2026-11-08 22:15:00.029319','2026-11-08|EVENING|doctor=8|time=null|status=NO_SHOW','2026-11-08|EVENING|doctor=8|time=null|status=CONFIRMED','Tự động đánh dấu không đến sau khi buổi khám kết thúc',24),(15,'COMPLETE',6,'2026-11-08 22:25:43.610245','2026-11-08|EVENING|doctor=8|status=COMPLETED','2026-11-08|EVENING|doctor=8|status=CHECKED_IN','Hoàn tất lịch hẹn theo lượt khám VD58FE3BA98314DCC',23),(16,'CREATE',161,'2026-11-08 22:32:42.137431','2026-11-08|EVENING|doctor=8|time=null|status=CONFIRMED',NULL,NULL,25),(17,'CHECK_IN',161,'2026-11-08 22:32:51.298335','2026-11-08|EVENING|doctor=8|status=CHECKED_IN','2026-11-08|EVENING|doctor=8|status=CONFIRMED','Check-in tiếp đón tại phòng khám',25),(18,'COMPLETE',6,'2026-11-08 22:39:51.758769','2026-11-08|EVENING|doctor=8|status=COMPLETED','2026-11-08|EVENING|doctor=8|status=CHECKED_IN','Hoàn tất lịch hẹn theo lượt khám V890BCB349F324BC4',25),(19,'CREATE',161,'2026-11-08 22:41:06.102206','2026-11-09|EVENING|doctor=8|time=null|status=CONFIRMED',NULL,NULL,26),(20,'CHECK_IN',161,'2026-11-09 14:46:27.256929','2026-11-09|EVENING|doctor=8|status=CHECKED_IN','2026-11-09|EVENING|doctor=8|status=CONFIRMED','Check-in tiếp đón tại phòng khám',26),(21,'COMPLETE',6,'2026-11-09 22:55:43.191524','2026-11-09|EVENING|doctor=8|status=COMPLETED','2026-11-09|EVENING|doctor=8|status=CHECKED_IN','Hoàn tất lịch hẹn theo lượt khám V8A3F25AAE8FB4CB0',26),(22,'CONFIRMED',262,'2026-11-12 19:34:05.000000','CONFIRMED','PENDING','Lễ tân gọi điện xác nhận lịch hẹn',28),(23,'NO_SHOW',1,'2026-11-12 19:45:00.024506','2026-11-12|MORNING|doctor=10|time=10:00|status=NO_SHOW','2026-11-12|MORNING|doctor=10|time=10:00|status=CONFIRMED','Tự động đánh dấu không đến sau khi buổi khám kết thúc',28),(24,'CREATE',4,'2026-11-13 19:52:44.443079','2026-11-13|EVENING|doctor=8|time=null|status=CONFIRMED',NULL,NULL,34),(25,'CHECK_IN',4,'2026-11-13 19:52:50.984675','2026-11-13|EVENING|doctor=8|status=CHECKED_IN','2026-11-13|EVENING|doctor=8|status=CONFIRMED','Check-in tiếp đón tại phòng khám',34),(26,'CREATE',4,'2026-11-13 19:55:28.981421','2026-11-13|EVENING|doctor=8|time=null|status=CONFIRMED',NULL,NULL,35),(27,'CHECK_IN',4,'2026-11-13 19:59:15.983347','2026-11-13|MORNING|doctor=9|status=CHECKED_IN','2026-11-13|MORNING|doctor=9|status=CONFIRMED','Check-in tiếp đón tại phòng khám',30),(28,'CREATE',4,'2026-11-13 20:11:25.154211','2026-11-13|EVENING|doctor=8|time=null|status=CONFIRMED',NULL,NULL,36),(29,'CHECK_IN',4,'2026-11-13 20:11:34.006142','2026-11-13|EVENING|doctor=8|status=CHECKED_IN','2026-11-13|EVENING|doctor=8|status=CONFIRMED','Check-in tiếp đón tại phòng khám',36),(30,'CREATE',4,'2026-11-13 20:30:31.614957','2026-11-13|EVENING|doctor=8|time=null|status=CONFIRMED',NULL,NULL,37),(31,'CHECK_IN',4,'2026-11-13 20:30:38.225862','2026-11-13|EVENING|doctor=8|status=CHECKED_IN','2026-11-13|EVENING|doctor=8|status=CONFIRMED','Check-in tiếp đón tại phòng khám',37),(32,'CREATE',4,'2026-11-13 20:41:56.447442','2026-11-13|EVENING|doctor=8|time=null|status=CONFIRMED',NULL,NULL,38),(33,'CREATE',4,'2026-11-13 20:45:55.890113','2026-11-13|EVENING|doctor=8|time=null|status=CONFIRMED',NULL,NULL,39),(34,'CREATE',4,'2026-11-13 20:56:40.612203','2026-11-13|MORNING|doctor=8|time=null|status=CONFIRMED',NULL,NULL,40),(35,'CREATE',4,'2026-11-13 20:57:20.301919','2026-11-13|MORNING|doctor=8|time=null|status=CONFIRMED',NULL,NULL,41),(36,'NO_SHOW',1,'2026-11-13 23:44:59.988449','2026-11-13|EVENING|doctor=8|time=null|status=NO_SHOW','2026-11-13|EVENING|doctor=8|time=null|status=CONFIRMED','Tự động đánh dấu không đến sau khi buổi khám kết thúc',35),(37,'NO_SHOW',1,'2026-11-13 23:45:00.000495','2026-11-13|EVENING|doctor=8|time=null|status=NO_SHOW','2026-11-13|EVENING|doctor=8|time=null|status=CONFIRMED','Tự động đánh dấu không đến sau khi buổi khám kết thúc',38),(38,'NO_SHOW',1,'2026-11-13 23:45:00.005821','2026-11-13|EVENING|doctor=8|time=null|status=NO_SHOW','2026-11-13|EVENING|doctor=8|time=null|status=CONFIRMED','Tự động đánh dấu không đến sau khi buổi khám kết thúc',39),(39,'NO_SHOW',1,'2026-11-13 23:59:59.984575','2026-11-13|MORNING|doctor=8|time=null|status=NO_SHOW','2026-11-13|MORNING|doctor=8|time=null|status=CONFIRMED','Tự động đánh dấu không đến sau khi buổi khám kết thúc',40),(40,'NO_SHOW',1,'2026-11-13 23:59:59.990591','2026-11-13|MORNING|doctor=8|time=null|status=NO_SHOW','2026-11-13|MORNING|doctor=8|time=null|status=CONFIRMED','Tự động đánh dấu không đến sau khi buổi khám kết thúc',41),(41,'CREATE',268,'2026-11-14 11:33:33.176156','2026-11-14|AFTERNOON|doctor=8|time=null|status=PENDING',NULL,'Bệnh nhân đặt lịch trực tuyến nhanh qua Drawer trang chủ',42),(42,'CONFIRM',4,'2026-11-14 11:33:54.348021','2026-11-14|AFTERNOON|doctor=8|status=CONFIRMED','2026-11-14|AFTERNOON|doctor=8|status=PENDING','Lễ tân xác nhận lịch khi bệnh nhân có mặt tại phòng khám',42),(43,'CHECK_IN',4,'2026-11-14 11:33:54.349081','2026-11-14|AFTERNOON|doctor=8|status=CHECKED_IN','2026-11-14|AFTERNOON|doctor=8|status=CONFIRMED','Tiếp đón và tạo lượt khám sau khi xác nhận',42),(44,'CREATE',4,'2026-11-14 16:39:43.337893','2026-11-14|EVENING|doctor=8|time=null|status=CONFIRMED',NULL,NULL,43),(45,'CHECK_IN',4,'2026-11-14 16:39:47.140595','2026-11-14|EVENING|doctor=8|status=CHECKED_IN','2026-11-14|EVENING|doctor=8|status=CONFIRMED','Check-in tiếp đón tại phòng khám',43),(46,'CREATE',4,'2026-11-14 16:40:59.975222','2026-11-14|EVENING|doctor=8|time=null|status=CONFIRMED',NULL,NULL,44),(47,'CHECK_IN',4,'2026-11-14 16:41:09.502576','2026-11-14|EVENING|doctor=8|status=CHECKED_IN','2026-11-14|EVENING|doctor=8|status=CONFIRMED','Check-in tiếp đón tại phòng khám',44),(48,'CREATE',4,'2026-11-20 09:11:00.482879','2026-11-20|MORNING|doctor=8|time=10:00|status=CONFIRMED',NULL,NULL,45),(49,'CREATE',4,'2026-11-20 09:11:14.431611','2026-11-20|MORNING|doctor=8|time=11:00|status=CONFIRMED',NULL,NULL,46),(50,'CHECK_IN',4,'2026-11-20 09:19:49.097740','2026-11-20|MORNING|doctor=8|status=CHECKED_IN','2026-11-20|MORNING|doctor=8|status=CONFIRMED','Check-in đúng giờ tại quầy tiếp đón',45),(51,'CHECK_IN',4,'2026-11-20 09:20:06.776555','2026-11-20|MORNING|doctor=8|status=CHECKED_IN','2026-11-20|MORNING|doctor=8|status=CONFIRMED','Check-in đúng giờ tại quầy tiếp đón',46),(52,'CREATE',4,'2026-11-20 12:33:43.634107','2026-11-20|EVENING|doctor=null|time=null|status=CONFIRMED',NULL,NULL,47),(53,'CHECK_IN',4,'2026-11-20 12:34:42.054781','2026-11-20|EVENING|doctor=none|status=CHECKED_IN','2026-11-20|EVENING|doctor=none|status=CONFIRMED','Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)',47),(54,'CREATE',4,'2026-11-20 12:36:35.986498','2026-11-20|EVENING|doctor=8|time=null|status=CONFIRMED',NULL,NULL,48),(55,'CHECK_IN',4,'2026-11-20 12:36:41.024459','2026-11-20|EVENING|doctor=8|status=CHECKED_IN','2026-11-20|EVENING|doctor=8|status=CONFIRMED','Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)',48),(56,'COMPLETE',269,'2026-11-20 12:38:46.705895','2026-11-20|EVENING|doctor=none|status=COMPLETED','2026-11-20|EVENING|doctor=none|status=CHECKED_IN','Hoàn tất lịch hẹn theo lượt khám V69D175FA889E412E',47),(57,'CREATE',4,'2026-11-20 13:41:41.981332','2026-11-20|EVENING|doctor=8|time=null|status=CONFIRMED',NULL,NULL,49),(58,'CREATE',4,'2026-11-20 13:42:11.061638','2026-11-20|EVENING|doctor=8|time=null|status=CONFIRMED',NULL,NULL,50),(59,'CREATE',4,'2026-11-20 13:42:47.594855','2026-11-20|EVENING|doctor=8|time=null|status=CONFIRMED',NULL,NULL,51),(60,'CREATE',5,'2026-11-20 13:44:19.188735','2026-11-20|EVENING|doctor=null|time=null|status=PENDING',NULL,'Bệnh nhân đặt lịch trực tuyến nhanh qua Drawer trang chủ',52),(61,'CREATE',5,'2026-11-20 13:44:33.950682','2026-11-20|EVENING|doctor=8|time=null|status=PENDING',NULL,'Bệnh nhân đặt lịch trực tuyến nhanh qua Drawer trang chủ',53),(62,'UPDATE',4,'2026-11-20 13:44:49.535630','2026-11-20|EVENING|doctor=8|time=null|status=PENDING','2026-11-20|EVENING|doctor=null|time=null|status=PENDING','Khách hàng yêu cầu đổi lịch khám',52),(63,'CREATE',4,'2026-11-20 13:59:27.906955','2026-11-20|AFTERNOON|doctor=null|time=null|status=CONFIRMED',NULL,NULL,54),(64,'CHECK_IN',4,'2026-11-20 13:59:35.049431','2026-11-20|EVENING|doctor=8|status=CHECKED_IN','2026-11-20|EVENING|doctor=8|status=CONFIRMED','Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)',50),(65,'CHECK_IN',4,'2026-11-20 14:00:13.822932','2026-11-20|AFTERNOON|doctor=none|status=CHECKED_IN','2026-11-20|AFTERNOON|doctor=none|status=CONFIRMED','Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)',54),(66,'CREATE',4,'2026-11-20 14:00:56.970796','2026-11-20|AFTERNOON|doctor=null|time=null|status=CONFIRMED',NULL,NULL,55),(67,'CREATE',4,'2026-11-20 14:01:11.975784','2026-11-20|AFTERNOON|doctor=null|time=null|status=CONFIRMED',NULL,NULL,56),(68,'COMPLETE',269,'2026-11-20 14:04:17.593228','2026-11-20|EVENING|doctor=8|status=COMPLETED','2026-11-20|EVENING|doctor=8|status=CHECKED_IN','Hoàn tất lịch hẹn theo lượt khám VE85F53E175FE4AF3',48),(69,'CHECK_IN',4,'2026-11-20 14:04:46.894134','2026-11-20|AFTERNOON|doctor=none|status=CHECKED_IN','2026-11-20|AFTERNOON|doctor=none|status=CONFIRMED','Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)',55),(70,'CHECK_IN',4,'2026-11-20 14:05:01.604444','2026-11-20|AFTERNOON|doctor=none|status=CHECKED_IN','2026-11-20|AFTERNOON|doctor=none|status=CONFIRMED','Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)',56),(71,'CREATE',4,'2026-11-20 14:07:35.671556','2026-11-20|AFTERNOON|doctor=null|time=null|status=CONFIRMED',NULL,NULL,57),(72,'CHECK_IN',4,'2026-11-20 14:07:44.409313','2026-11-20|AFTERNOON|doctor=none|status=CHECKED_IN','2026-11-20|AFTERNOON|doctor=none|status=CONFIRMED','Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)',57),(73,'NO_SHOW',1,'2026-11-20 23:29:00.059908','2026-11-20|EVENING|doctor=8|time=null|status=NO_SHOW','2026-11-20|EVENING|doctor=8|time=null|status=CONFIRMED','Tự động đánh dấu không đến sau quá 30 phút kể từ giờ hẹn',49),(74,'NO_SHOW',1,'2026-11-20 23:29:00.192207','2026-11-20|EVENING|doctor=8|time=null|status=NO_SHOW','2026-11-20|EVENING|doctor=8|time=null|status=CONFIRMED','Tự động đánh dấu không đến sau quá 30 phút kể từ giờ hẹn',51),(75,'CONFIRM',1,'2026-11-20 23:29:00.214205','2026-11-20|EVENING|doctor=8|time=null|status=CONFIRMED','2026-11-20|EVENING|doctor=8|time=null|status=PENDING','Hệ thống tự động xác nhận trước khi chuyển NO_SHOW do quá 30 phút',52),(76,'NO_SHOW',1,'2026-11-20 23:29:00.215205','2026-11-20|EVENING|doctor=8|time=null|status=NO_SHOW','2026-11-20|EVENING|doctor=8|time=null|status=CONFIRMED','Tự động đánh dấu không đến sau quá 30 phút kể từ giờ hẹn',52),(77,'CONFIRM',1,'2026-11-20 23:29:00.239207','2026-11-20|EVENING|doctor=8|time=null|status=CONFIRMED','2026-11-20|EVENING|doctor=8|time=null|status=PENDING','Hệ thống tự động xác nhận trước khi chuyển NO_SHOW do quá 30 phút',53),(78,'NO_SHOW',1,'2026-11-20 23:29:00.240218','2026-11-20|EVENING|doctor=8|time=null|status=NO_SHOW','2026-11-20|EVENING|doctor=8|time=null|status=CONFIRMED','Tự động đánh dấu không đến sau quá 30 phút kể từ giờ hẹn',53),(79,'CREATE',4,'2026-11-21 15:14:51.673637','2026-11-21|AFTERNOON|doctor=null|time=null|status=CONFIRMED',NULL,NULL,58),(80,'CREATE',4,'2026-11-21 15:15:09.046785','2026-11-21|AFTERNOON|doctor=null|time=null|status=CONFIRMED',NULL,NULL,59),(81,'CHECK_IN',4,'2026-11-21 15:15:13.686220','2026-11-21|AFTERNOON|doctor=none|status=CHECKED_IN','2026-11-21|AFTERNOON|doctor=none|status=CONFIRMED','Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)',59),(82,'CHECK_IN',4,'2026-11-21 15:15:18.398623','2026-11-21|AFTERNOON|doctor=none|status=CHECKED_IN','2026-11-21|AFTERNOON|doctor=none|status=CONFIRMED','Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)',58),(83,'CREATE',4,'2026-11-21 15:21:05.377264','2026-11-21|AFTERNOON|doctor=null|time=null|status=CONFIRMED',NULL,NULL,60),(84,'CHECK_IN',4,'2026-11-21 15:21:14.774669','2026-11-21|AFTERNOON|doctor=none|status=CHECKED_IN','2026-11-21|AFTERNOON|doctor=none|status=CONFIRMED','Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)',60),(85,'CREATE',4,'2026-11-22 08:11:18.883886','2026-11-22|MORNING|doctor=null|time=null|status=CONFIRMED',NULL,NULL,61),(86,'CHECK_IN',4,'2026-11-22 08:11:23.239598','2026-11-22|MORNING|doctor=none|status=CHECKED_IN','2026-11-22|MORNING|doctor=none|status=CONFIRMED','Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)',61),(87,'CREATE',4,'2026-11-22 10:10:14.925441','2026-11-22|EVENING|doctor=null|time=null|status=CONFIRMED',NULL,NULL,62),(88,'CREATE',4,'2026-11-22 11:20:39.523376','2026-11-22|AFTERNOON|doctor=null|time=null|status=CONFIRMED',NULL,NULL,63),(89,'CREATE',4,'2026-11-22 11:22:19.759931','2026-11-22|AFTERNOON|doctor=null|time=null|status=CONFIRMED',NULL,NULL,64),(90,'CHECK_IN',4,'2026-11-22 11:22:27.727466','2026-11-22|AFTERNOON|doctor=none|status=CHECKED_IN','2026-11-22|AFTERNOON|doctor=none|status=CONFIRMED','Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)',64),(91,'NO_SHOW',1,'2026-11-22 17:30:00.040475','2026-11-22|AFTERNOON|doctor=null|time=null|status=NO_SHOW','2026-11-22|AFTERNOON|doctor=null|time=null|status=CONFIRMED','Tự động đánh dấu không đến sau quá 30 phút kể từ giờ hẹn',63),(92,'NO_SHOW',1,'2026-11-23 09:45:18.573015','2026-11-22|EVENING|doctor=null|time=null|status=NO_SHOW','2026-11-22|EVENING|doctor=null|time=null|status=CONFIRMED','Tự động đánh dấu không đến sau quá 30 phút kể từ giờ hẹn',62),(93,'CREATE',4,'2026-11-25 22:30:21.123868','2026-11-25|EVENING|doctor=null|time=null|status=CONFIRMED',NULL,NULL,65),(94,'CHECK_IN',4,'2026-11-25 22:30:25.760882','2026-11-25|EVENING|doctor=none|status=CHECKED_IN','2026-11-25|EVENING|doctor=none|status=CONFIRMED','Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)',65),(95,'CREATE',4,'2026-11-25 22:34:46.802067','2026-11-25|EVENING|doctor=null|time=null|status=CONFIRMED',NULL,NULL,66),(96,'CHECK_IN',4,'2026-11-25 22:34:52.661134','2026-11-25|EVENING|doctor=none|status=CHECKED_IN','2026-11-25|EVENING|doctor=none|status=CONFIRMED','Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)',66),(97,'COMPLETE',4,'2026-11-25 23:03:47.130883','2026-11-25|EVENING|doctor=none|status=COMPLETED','2026-11-25|EVENING|doctor=none|status=CHECKED_IN','Hoàn tất lịch hẹn theo lượt khám VE56DDB6702414CB7',65),(98,'CREATE',4,'2026-11-26 10:53:42.874380','2026-11-26|AFTERNOON|doctor=null|time=null|status=CONFIRMED',NULL,NULL,67),(99,'CHECK_IN',4,'2026-11-26 10:53:49.713498','2026-11-26|AFTERNOON|doctor=none|status=CHECKED_IN','2026-11-26|AFTERNOON|doctor=none|status=CONFIRMED','Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)',67),(100,'CREATE',4,'2026-11-28 16:06:30.077813','2026-11-28|AFTERNOON|doctor=null|time=null|status=CONFIRMED',NULL,NULL,68),(101,'CHECK_IN',4,'2026-11-28 16:06:37.796189','2026-11-28|AFTERNOON|doctor=none|status=CHECKED_IN','2026-11-28|AFTERNOON|doctor=none|status=CONFIRMED','Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)',68),(102,'CREATE',288,'2026-11-28 17:01:20.917846','2026-11-28|EVENING|doctor=24|time=18:00|status=PENDING',NULL,NULL,69),(103,'CANCEL',288,'2026-11-28 17:04:27.721160','2026-11-28|EVENING|doctor=24|time=18:00|status=CANCELLED','2026-11-28|EVENING|doctor=24|time=18:00|status=PENDING','Bệnh nhân bận hoặc đổi kế hoạch',69),(104,'CREATE',4,'2026-11-28 17:44:09.856271','2026-11-28|EVENING|doctor=null|time=null|status=CONFIRMED',NULL,NULL,70),(105,'CHECK_IN',4,'2026-11-28 17:44:19.422590','2026-11-28|EVENING|doctor=none|status=CHECKED_IN','2026-11-28|EVENING|doctor=none|status=CONFIRMED','Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)',70),(106,'CREATE',4,'2026-11-28 17:59:44.382831','2026-11-28|EVENING|doctor=null|time=null|status=CONFIRMED',NULL,NULL,71),(107,'CHECK_IN',4,'2026-11-28 17:59:53.156898','2026-11-28|EVENING|doctor=none|status=CHECKED_IN','2026-11-28|EVENING|doctor=none|status=CONFIRMED','Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)',71);
/*!40000 ALTER TABLE `appointment_histories` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `appointment_resource_reservations`
--

DROP TABLE IF EXISTS `appointment_resource_reservations`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `appointment_resource_reservations` (
  `reservation_id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `end_at` datetime(6) NOT NULL,
  `is_room_exclusive` bit(1) NOT NULL,
  `released_at` datetime(6) DEFAULT NULL,
  `released_reason` varchar(50) DEFAULT NULL,
  `resource_id` bigint NOT NULL,
  `resource_type` enum('CHAIR','DOCTOR','EQUIPMENT','ROOM') NOT NULL,
  `start_at` datetime(6) NOT NULL,
  `status` enum('CANCELLED','RELEASED','RESERVED') NOT NULL,
  `usage_scope` enum('FULL_STAY','PREP','PROCEDURE','TURNOVER') NOT NULL,
  `appointment_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  PRIMARY KEY (`reservation_id`),
  KEY `idx_res_lookup` (`branch_id`,`resource_type`,`resource_id`,`status`,`start_at`,`end_at`),
  KEY `idx_res_appt_status` (`appointment_id`,`status`),
  CONSTRAINT `FKilp12lqu362s4uysh2uk9frav` FOREIGN KEY (`appointment_id`) REFERENCES `appointments` (`appointment_id`),
  CONSTRAINT `FKot0rbmc3y22lan9bhvu7i8ile` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `appointment_resource_reservations`
--

LOCK TABLES `appointment_resource_reservations` WRITE;
/*!40000 ALTER TABLE `appointment_resource_reservations` DISABLE KEYS */;
/*!40000 ALTER TABLE `appointment_resource_reservations` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `appointment_session_policies`
--

DROP TABLE IF EXISTS `appointment_session_policies`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `appointment_session_policies` (
  `policy_id` bigint NOT NULL AUTO_INCREMENT,
  `appointment_date` date NOT NULL,
  `branch_capacity` int NOT NULL,
  `doctor_capacity` int NOT NULL,
  `preferred_session` enum('AFTERNOON','ANY','EVENING','MORNING') NOT NULL,
  `branch_id` bigint NOT NULL,
  PRIMARY KEY (`policy_id`),
  UNIQUE KEY `uk_appt_session_policy` (`branch_id`,`appointment_date`,`preferred_session`),
  CONSTRAINT `FKqyo9pgs0ydynhayesuwq9ow2t` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`),
  CONSTRAINT `chk_appt_policy_branch_capacity` CHECK ((`branch_capacity` >= 0)),
  CONSTRAINT `chk_appt_policy_doctor_capacity` CHECK ((`doctor_capacity` >= 0))
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `appointment_session_policies`
--

LOCK TABLES `appointment_session_policies` WRITE;
/*!40000 ALTER TABLE `appointment_session_policies` DISABLE KEYS */;
INSERT INTO `appointment_session_policies` VALUES (1,'2026-11-12',20,8,'MORNING',1),(2,'2026-11-12',20,8,'MORNING',2);
/*!40000 ALTER TABLE `appointment_session_policies` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `appointment_session_windows`
--

DROP TABLE IF EXISTS `appointment_session_windows`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `appointment_session_windows` (
  `window_id` bigint NOT NULL AUTO_INCREMENT,
  `end_time` time NOT NULL,
  `is_active` bit(1) NOT NULL DEFAULT b'1',
  `preferred_session` enum('AFTERNOON','ANY','EVENING','MORNING') NOT NULL,
  `start_time` time NOT NULL,
  `branch_id` bigint NOT NULL,
  PRIMARY KEY (`window_id`),
  UNIQUE KEY `uk_appt_session_window` (`branch_id`,`preferred_session`),
  CONSTRAINT `FKcrv8r3rvc33840tduaffk6vqw` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`),
  CONSTRAINT `chk_appt_window_time` CHECK ((`start_time` < `end_time`))
) ENGINE=InnoDB AUTO_INCREMENT=19 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `appointment_session_windows`
--

LOCK TABLES `appointment_session_windows` WRITE;
/*!40000 ALTER TABLE `appointment_session_windows` DISABLE KEYS */;
INSERT INTO `appointment_session_windows` VALUES (1,'12:00:00',_binary '','MORNING','08:00:00',498),(2,'12:00:00',_binary '','MORNING','08:00:00',2),(3,'12:00:00',_binary '','MORNING','08:00:00',1),(4,'17:30:00',_binary '','AFTERNOON','13:30:00',498),(5,'17:30:00',_binary '','AFTERNOON','13:30:00',2),(6,'17:30:00',_binary '','AFTERNOON','13:30:00',1),(7,'20:00:00',_binary '','EVENING','17:30:00',498),(8,'20:00:00',_binary '','EVENING','17:30:00',2),(9,'23:55:00',_binary '','EVENING','18:00:00',1),(16,'12:00:00',_binary '','MORNING','08:00:00',499),(17,'17:30:00',_binary '','AFTERNOON','13:30:00',499),(18,'20:00:00',_binary '','EVENING','18:00:00',499);
/*!40000 ALTER TABLE `appointment_session_windows` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `appointments`
--

DROP TABLE IF EXISTS `appointments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `appointments` (
  `appointment_id` bigint NOT NULL AUTO_INCREMENT,
  `appointment_code` varchar(20) NOT NULL,
  `profile_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `doctor_id` bigint DEFAULT NULL,
  `service_id` bigint DEFAULT NULL,
  `appointment_date` date NOT NULL COMMENT 'Đặt lịch theo ngày',
  `preferred_session` enum('AFTERNOON','ANY','EVENING','MORNING') NOT NULL,
  `expected_time` time DEFAULT NULL,
  `initial_symptoms` varchar(500) DEFAULT NULL,
  `source` enum('CHATBOT','ONLINE','PHONE','RECEPTIONIST') NOT NULL,
  `status` enum('CANCELLED','CHECKED_IN','COMPLETED','CONFIRMED','NO_SHOW','PENDING') NOT NULL,
  `reschedule_count` int NOT NULL DEFAULT '0',
  `cancel_reason` varchar(255) DEFAULT NULL,
  `cancelled_by` bigint DEFAULT NULL,
  `cancelled_at` datetime DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `duration_minutes` int NOT NULL,
  `expected_end_time` time DEFAULT NULL,
  `booking_group_code` varchar(40) DEFAULT NULL,
  `doctor_required_in_prep_snapshot` bit(1) NOT NULL,
  `doctor_required_in_turnover_snapshot` bit(1) NOT NULL,
  `is_room_exclusive_snapshot` bit(1) NOT NULL,
  `preparation_duration_minutes` int DEFAULT NULL,
  `procedure_duration_minutes` int DEFAULT NULL,
  `resource_conflict_note` varchar(500) DEFAULT NULL,
  `resource_status` enum('NEEDS_REASSIGNMENT','OK') DEFAULT NULL,
  `turnover_duration_minutes` int DEFAULT NULL,
  `assigned_chair_id` bigint DEFAULT NULL,
  `assigned_room_id` bigint DEFAULT NULL,
  `is_doctor_requested` bit(1) NOT NULL,
  `overlap_warning_acknowledged` bit(1) NOT NULL,
  `overlap_warning_note` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`appointment_id`),
  UNIQUE KEY `uk_appt_code` (`appointment_code`),
  KEY `idx_appt_branch_date` (`branch_id`,`appointment_date`,`status`),
  KEY `fk_appt_profile` (`profile_id`),
  KEY `fk_appt_service` (`service_id`),
  KEY `idx_appt_slot_lookup` (`branch_id`,`appointment_date`,`preferred_session`,`expected_time`,`doctor_id`),
  KEY `idx_appt_doctor_date_status_time` (`doctor_id`,`appointment_date`,`status`,`expected_time`,`expected_end_time`),
  KEY `idx_appt_noshow_scan` (`status`,`appointment_date`,`expected_time`),
  KEY `FKluscdqtuk5g2nw7cd9pvdwt2k` (`assigned_chair_id`),
  KEY `FKixxon1ch6fv7lowhmgnf6u2g0` (`assigned_room_id`),
  CONSTRAINT `fk_appt_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_appt_doctor` FOREIGN KEY (`doctor_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_appt_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_appt_service` FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`) ON DELETE SET NULL,
  CONSTRAINT `FKixxon1ch6fv7lowhmgnf6u2g0` FOREIGN KEY (`assigned_room_id`) REFERENCES `rooms` (`room_id`),
  CONSTRAINT `FKluscdqtuk5g2nw7cd9pvdwt2k` FOREIGN KEY (`assigned_chair_id`) REFERENCES `dental_chairs` (`chair_id`)
) ENGINE=InnoDB AUTO_INCREMENT=72 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Lịch hẹn khám';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `appointments`
--

LOCK TABLES `appointments` WRITE;
/*!40000 ALTER TABLE `appointments` DISABLE KEYS */;
INSERT INTO `appointments` VALUES (1,'TK261031-6777',1,1,1,9,'2026-10-31','MORNING','09:00:00','Tái khám kiểm tra sau điều trị','RECEPTIONIST','NO_SHOW',0,NULL,NULL,NULL,'2026-10-24 14:26:59',0,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(2,'LHFT0701',3,1,NULL,NULL,'2026-10-28','MORNING','09:00:00','Đau răng hàm dưới','RECEPTIONIST','NO_SHOW',0,NULL,NULL,NULL,'2026-10-28 19:50:39',0,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(3,'LHFT0702',4,1,NULL,NULL,'2026-10-28','MORNING','09:00:00','Ê buốt khi uống lạnh','RECEPTIONIST','PENDING',0,NULL,NULL,NULL,'2026-10-28 19:50:39',0,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(4,'LHFT0705',7,1,NULL,NULL,'2026-10-28','MORNING','09:00:00','Kiểm tra định kỳ','RECEPTIONIST','CANCELLED',0,NULL,NULL,NULL,'2026-10-28 19:50:39',0,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(5,'LHFT0706',8,1,NULL,NULL,'2026-10-28','MORNING','09:00:00','Tư vấn chỉnh nha','RECEPTIONIST','NO_SHOW',0,NULL,NULL,NULL,'2026-10-28 19:50:39',0,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(6,'LHFT0707',9,1,NULL,NULL,'2026-10-29','MORNING','09:00:00','Cạo vôi răng','RECEPTIONIST','NO_SHOW',0,NULL,NULL,NULL,'2026-10-28 19:50:39',0,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(7,'LHFT0708',10,1,NULL,NULL,'2026-10-28','MORNING','09:00:00','Đau khi nhai','RECEPTIONIST','NO_SHOW',0,NULL,NULL,NULL,'2026-10-28 19:50:39',0,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(8,'LHFT0710',12,1,NULL,NULL,'2026-10-28','MORNING','09:00:00','Khám tổng quát','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-10-28 19:50:39',0,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(9,'LHFT0711',13,2,NULL,NULL,'2026-10-28','MORNING','09:00:00','Kiểm tra răng','RECEPTIONIST','NO_SHOW',0,NULL,NULL,NULL,'2026-10-28 19:50:39',0,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(17,'LH460872C904544AD9',15,1,8,12,'2026-11-02','MORNING',NULL,'đau răng','ONLINE','PENDING',0,NULL,NULL,NULL,'2026-11-02 19:43:05',0,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(18,'TEST920b7552d9d611f1',15,1,8,NULL,'2026-11-06','EVENING','19:00:00','Dữ liệu test: khám răng để kiểm tra luồng lập hóa đơn','ONLINE','COMPLETED',0,NULL,NULL,NULL,'2026-11-05 10:00:00',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(19,'testappoiment123',2,1,8,NULL,'2026-11-06','EVENING','20:00:00','test2','ONLINE','COMPLETED',0,NULL,NULL,NULL,'2026-11-05 10:00:00',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(20,'LH41FEAFC264634D6F',15,1,NULL,NULL,'2026-11-08','AFTERNOON','15:15:00',NULL,'RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-08 15:02:01',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(21,'LH19FBCC6A21EE40',2,1,NULL,NULL,'2026-11-08','EVENING',NULL,NULL,'ONLINE','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-08 16:19:22',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(22,'TESTd55bf20bdb7811f1',15,1,8,NULL,'2026-11-06','EVENING','19:00:00','Dữ liệu test: khám răng để kiểm tra luồng lập hóa đơn','ONLINE','NO_SHOW',0,NULL,NULL,NULL,'2026-11-05 10:00:00',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(23,'TESTae0688f0db7911f1',1,1,8,NULL,'2026-11-08','EVENING','19:00:00','Dữ liệu test: khám răng để kiểm tra luồng lập hóa đơn','ONLINE','COMPLETED',0,NULL,NULL,NULL,'2026-11-07 10:00:00',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(24,'LHE43276EF7D524E93',14,1,8,NULL,'2026-11-08','EVENING',NULL,'123','RECEPTIONIST','NO_SHOW',0,NULL,NULL,NULL,'2026-11-08 22:07:12',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(25,'LHEE5A92B69996478B',14,1,8,NULL,'2026-11-08','EVENING',NULL,'1','RECEPTIONIST','COMPLETED',0,NULL,NULL,NULL,'2026-11-08 22:32:42',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(26,'LH9E888FB41CC64AEF',14,1,8,NULL,'2026-11-09','EVENING',NULL,'lươt 2','RECEPTIONIST','COMPLETED',0,NULL,NULL,NULL,'2026-11-08 22:41:06',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(27,'LH-SEED-01',16,1,9,19,'2026-11-12','MORNING','09:00:00','Đau nhức răng khôn R48 hàm dưới phải','ONLINE','COMPLETED',0,NULL,NULL,NULL,'2026-11-12 19:34:05',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(28,'LH-SEED-02',17,2,10,14,'2026-11-12','MORNING','10:00:00','Kiểm tra sâu răng và ê buốt R36','ONLINE','NO_SHOW',0,NULL,NULL,NULL,'2026-11-12 19:34:05',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(29,'LH-SEED-03',18,2,10,15,'2026-11-12','AFTERNOON','14:30:00','Lấy cao răng định kỳ','ONLINE','PENDING',0,NULL,NULL,NULL,'2026-11-12 19:34:05',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(30,'LH-SEED-04',16,1,9,14,'2026-11-13','MORNING','09:30:00','Tái khám cắt chỉ sau nhổ răng','ONLINE','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-12 19:34:05',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(34,'LHDC5604620B23459F',14,498,8,NULL,'2026-11-13','EVENING',NULL,'123','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-13 19:52:44',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(35,'LHB248034A323F43D3',14,1,8,NULL,'2026-11-13','EVENING',NULL,'234','RECEPTIONIST','NO_SHOW',0,NULL,NULL,NULL,'2026-11-13 19:55:29',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(36,'LH0F1CE14D44FB4646',2,498,8,5,'2026-11-13','EVENING',NULL,'123','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-13 20:11:25',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(37,'LH12EE9A4AA1A14688',15,498,8,NULL,'2026-11-13','EVENING',NULL,'123','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-13 20:30:32',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(38,'LHE54C7E520F734795',2,498,8,NULL,'2026-11-13','EVENING',NULL,'32','RECEPTIONIST','NO_SHOW',0,NULL,NULL,NULL,'2026-11-13 20:41:56',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(39,'LH170F57F0EC2B4495',14,498,8,NULL,'2026-11-13','EVENING',NULL,'123','RECEPTIONIST','NO_SHOW',0,NULL,NULL,NULL,'2026-11-13 20:45:56',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(40,'LH75CB4FDD297B4F6B',14,1,8,NULL,'2026-11-13','MORNING',NULL,'123','RECEPTIONIST','NO_SHOW',0,NULL,NULL,NULL,'2026-11-13 20:56:41',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(41,'LH9C4A8778B8ED4045',15,1,8,NULL,'2026-11-13','MORNING',NULL,'123','RECEPTIONIST','NO_SHOW',0,NULL,NULL,NULL,'2026-11-13 20:57:20',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(42,'LH21F63396ED1046',19,1,8,NULL,'2026-11-14','AFTERNOON',NULL,NULL,'ONLINE','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-14 11:33:33',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(43,'LHC580E1806C164CE3',2,498,8,NULL,'2026-11-14','EVENING',NULL,'j','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-14 16:39:43',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(44,'LHE355A30B20F64B0E',14,1,8,NULL,'2026-11-14','EVENING',NULL,'q','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-14 16:41:00',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(45,'LH664918027CA641E0',18,498,8,NULL,'2026-11-20','MORNING','10:00:00','1','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-20 09:11:00',30,'10:30:00',NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(46,'LHBE32F02C5E5C4BD8',17,498,8,NULL,'2026-11-20','MORNING','11:00:00','2','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-20 09:11:14',30,'11:30:00',NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(47,'LH46A838FAFDD547F9',5,1,NULL,NULL,'2026-11-20','EVENING',NULL,'3','RECEPTIONIST','COMPLETED',0,NULL,NULL,NULL,'2026-11-20 12:33:44',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(48,'LH97B1C67C70CB4E42',9,1,8,NULL,'2026-11-20','EVENING',NULL,'4','RECEPTIONIST','COMPLETED',0,NULL,NULL,NULL,'2026-11-20 12:36:36',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(49,'LHB6CCD264F41E4D04',18,1,8,NULL,'2026-11-20','EVENING',NULL,'4','RECEPTIONIST','NO_SHOW',0,NULL,NULL,NULL,'2026-11-20 13:41:42',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(50,'LH729F34735A4745BF',6,1,8,NULL,'2026-11-20','EVENING',NULL,'h','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-20 13:42:11',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(51,'LHB5A617E394414CE6',6,1,8,NULL,'2026-11-20','EVENING',NULL,'5','RECEPTIONIST','NO_SHOW',0,NULL,NULL,NULL,'2026-11-20 13:42:48',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(52,'LHAF09BE386D2942',14,1,8,NULL,'2026-11-20','EVENING',NULL,'Khám tổng quát','ONLINE','NO_SHOW',0,NULL,NULL,NULL,'2026-11-20 13:44:19',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(53,'LHAEDC9A95CACC4E',14,1,8,NULL,'2026-11-20','EVENING',NULL,NULL,'ONLINE','NO_SHOW',0,NULL,NULL,NULL,'2026-11-20 13:44:34',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(54,'LHDABE28C1CCC94961',1,1,NULL,NULL,'2026-11-20','AFTERNOON',NULL,'5','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-20 13:59:28',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(55,'LHCC932DCBAB1E404A',4,1,NULL,NULL,'2026-11-20','AFTERNOON',NULL,'3','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-20 14:00:57',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(56,'LH82BB3AD53DCD4FBD',2,1,NULL,NULL,'2026-11-20','AFTERNOON',NULL,'6','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-20 14:01:12',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(57,'LH0991421404FC4E0B',19,1,NULL,NULL,'2026-11-20','AFTERNOON',NULL,'u','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-20 14:07:36',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(58,'LH79798DE9C8934215',20,1,NULL,NULL,'2026-11-21','AFTERNOON',NULL,'2','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-21 15:14:52',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(59,'LH39281ECBA0404367',18,1,NULL,NULL,'2026-11-21','AFTERNOON',NULL,'3','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-21 15:15:09',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(60,'LH5973EDBAC1A041C0',2,1,NULL,NULL,'2026-11-21','AFTERNOON',NULL,'5','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-21 15:21:05',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(61,'LH14CF47AD3C694138',20,1,NULL,NULL,'2026-11-22','MORNING',NULL,'1','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-22 08:11:19',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(62,'LH8075C356D65E4D7D',20,1,NULL,NULL,'2026-11-22','EVENING',NULL,'4','RECEPTIONIST','NO_SHOW',0,NULL,NULL,NULL,'2026-11-22 10:10:15',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(63,'LH09EDD6CD4CA94B70',22,1,NULL,NULL,'2026-11-22','AFTERNOON',NULL,'3','RECEPTIONIST','NO_SHOW',0,NULL,NULL,NULL,'2026-11-22 11:20:40',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(64,'LH9164459F4327403F',16,1,NULL,NULL,'2026-11-22','AFTERNOON',NULL,'3','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-22 11:22:20',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(65,'LHBFDE298AF8C54243',4,1,NULL,56,'2026-11-25','EVENING',NULL,'f','RECEPTIONIST','COMPLETED',0,NULL,NULL,NULL,'2026-11-25 22:30:21',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(66,'LH66299828D2B84FA4',6,1,NULL,29,'2026-11-25','EVENING',NULL,'g','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-25 22:34:47',75,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(67,'LH5D327E1A6AC74A2C',30,1,NULL,NULL,'2026-11-26','AFTERNOON',NULL,'h','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-26 10:53:43',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(68,'LH9C468CAC23444082',2,1,NULL,33,'2026-11-28','AFTERNOON',NULL,'4','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-28 16:06:30',45,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(69,'LHEC4150811EF248CD',38,499,24,NULL,'2026-11-28','EVENING','18:00:00',NULL,'ONLINE','CANCELLED',0,'Bệnh nhân bận hoặc đổi kế hoạch',288,'2026-11-28 17:04:28','2026-11-28 17:01:21',30,'18:30:00',NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '',_binary '\0',NULL),(70,'LH31B48E41AB0946CE',18,1,NULL,31,'2026-11-28','EVENING',NULL,'28-11','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-28 17:44:10',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL),(71,'LHE1F76BB2A13F40A7',37,1,NULL,31,'2026-11-28','EVENING',NULL,'d','RECEPTIONIST','CHECKED_IN',0,NULL,NULL,NULL,'2026-11-28 17:59:44',30,NULL,NULL,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,NULL,_binary '\0',_binary '\0',NULL);
/*!40000 ALTER TABLE `appointments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `attendance_records`
--

DROP TABLE IF EXISTS `attendance_records`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `attendance_records` (
  `attendance_id` bigint NOT NULL AUTO_INCREMENT,
  `staff_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `work_date` date NOT NULL,
  `check_in_at` datetime DEFAULT NULL,
  `check_in_ip` varchar(45) DEFAULT NULL,
  `check_out_at` datetime DEFAULT NULL,
  `check_out_ip` varchar(45) DEFAULT NULL,
  `is_valid_network` tinyint(1) NOT NULL DEFAULT '0',
  `worked_minutes` int DEFAULT NULL,
  `status` enum('ABSENT','EARLY_LEAVE','LATE','ON_LEAVE','ON_TIME') NOT NULL,
  `notes` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`attendance_id`),
  UNIQUE KEY `uk_attendance` (`staff_id`,`work_date`),
  KEY `fk_att_branch` (`branch_id`),
  CONSTRAINT `fk_att_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_att_staff` FOREIGN KEY (`staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=16 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `attendance_records`
--

LOCK TABLES `attendance_records` WRITE;
/*!40000 ALTER TABLE `attendance_records` DISABLE KEYS */;
INSERT INTO `attendance_records` VALUES (1,2,1,'2026-11-11','2026-11-11 07:55:00','192.168.1.10','2026-11-11 17:35:00','192.168.1.10',1,520,'ON_TIME','Chấm công hợp lệ tại cơ sở'),(2,4,1,'2026-11-11','2026-11-11 07:55:00','192.168.1.10','2026-11-11 17:35:00','192.168.1.10',1,520,'ON_TIME','Chấm công hợp lệ tại cơ sở'),(3,6,1,'2026-11-11','2026-11-11 07:55:00','192.168.1.10','2026-11-11 17:35:00','192.168.1.10',1,520,'ON_TIME','Chấm công hợp lệ tại cơ sở'),(4,7,1,'2026-11-11','2026-11-11 07:55:00','192.168.1.10','2026-11-11 17:35:00','192.168.1.10',1,520,'ON_TIME','Chấm công hợp lệ tại cơ sở'),(5,8,1,'2026-11-11','2026-11-11 07:55:00','192.168.1.10','2026-11-11 17:35:00','192.168.1.10',1,520,'ON_TIME','Chấm công hợp lệ tại cơ sở'),(6,9,1,'2026-11-11','2026-11-11 07:55:00','192.168.1.10','2026-11-11 17:35:00','192.168.1.10',1,520,'ON_TIME','Chấm công hợp lệ tại cơ sở'),(7,10,2,'2026-11-11','2026-11-11 07:55:00','192.168.1.10','2026-11-11 17:35:00','192.168.1.10',1,520,'ON_TIME','Chấm công hợp lệ tại cơ sở'),(8,11,1,'2026-11-11','2026-11-11 07:55:00','192.168.1.10','2026-11-11 17:35:00','192.168.1.10',1,520,'ON_TIME','Chấm công hợp lệ tại cơ sở'),(9,12,1,'2026-11-11','2026-11-11 07:55:00','192.168.1.10','2026-11-11 17:35:00','192.168.1.10',1,520,'ON_TIME','Chấm công hợp lệ tại cơ sở');
/*!40000 ALTER TABLE `attendance_records` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `booking_consultation_logs`
--

DROP TABLE IF EXISTS `booking_consultation_logs`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `booking_consultation_logs` (
  `log_id` bigint NOT NULL AUTO_INCREMENT,
  `action` enum('CLAIM','CLOSE','CONTACT','CONVERT','HANDOVER') NOT NULL,
  `contact_result` enum('BUSY','CALLBACK_LATER','CONNECTED','DECLINED','NO_ANSWER','WRONG_NUMBER') DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `new_status` enum('CANCELLED','CLOSED','CONTACTED','CONVERTED','NEW') DEFAULT NULL,
  `notes` varchar(1000) DEFAULT NULL,
  `old_status` enum('CANCELLED','CLOSED','CONTACTED','CONVERTED','NEW') DEFAULT NULL,
  `actor_user_id` bigint NOT NULL,
  `request_id` bigint NOT NULL,
  `target_user_id` bigint DEFAULT NULL,
  PRIMARY KEY (`log_id`),
  KEY `idx_bcl_request_created` (`request_id`,`created_at`,`log_id`),
  KEY `FKdc9u7qh5gxirs5nimx0a5yuf1` (`actor_user_id`),
  KEY `FKsxfjko7gajhoe14h7mmkcvkea` (`target_user_id`),
  CONSTRAINT `FKdc9u7qh5gxirs5nimx0a5yuf1` FOREIGN KEY (`actor_user_id`) REFERENCES `users` (`user_id`),
  CONSTRAINT `FKsxfjko7gajhoe14h7mmkcvkea` FOREIGN KEY (`target_user_id`) REFERENCES `users` (`user_id`),
  CONSTRAINT `FKtcrxf4s03j9psdl126ocdjvsd` FOREIGN KEY (`request_id`) REFERENCES `booking_consultation_requests` (`request_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `booking_consultation_logs`
--

LOCK TABLES `booking_consultation_logs` WRITE;
/*!40000 ALTER TABLE `booking_consultation_logs` DISABLE KEYS */;
/*!40000 ALTER TABLE `booking_consultation_logs` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `booking_consultation_requests`
--

DROP TABLE IF EXISTS `booking_consultation_requests`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `booking_consultation_requests` (
  `request_id` bigint NOT NULL AUTO_INCREMENT,
  `claimed_at` datetime(6) DEFAULT NULL,
  `close_reason` varchar(500) DEFAULT NULL,
  `closed_at` datetime(6) DEFAULT NULL,
  `convert_request_key` varchar(64) DEFAULT NULL,
  `converted_at` datetime(6) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `guest_name` varchar(150) NOT NULL,
  `guest_phone` varchar(20) NOT NULL,
  `last_contacted_at` datetime(6) DEFAULT NULL,
  `notes` varchar(500) DEFAULT NULL,
  `preferred_date` date NOT NULL,
  `preferred_session` enum('AFTERNOON','ANY','EVENING','MORNING') NOT NULL,
  `preferred_time` time DEFAULT NULL,
  `request_code` varchar(30) NOT NULL,
  `request_key` varchar(64) NOT NULL,
  `status` enum('CANCELLED','CLOSED','CONTACTED','CONVERTED','NEW') NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `version` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `converted_appointment_id` bigint DEFAULT NULL,
  `handled_by_user_id` bigint DEFAULT NULL,
  `preferred_doctor_id` bigint DEFAULT NULL,
  `service_id` bigint DEFAULT NULL,
  PRIMARY KEY (`request_id`),
  UNIQUE KEY `uk_bcr_request_code` (`request_code`),
  UNIQUE KEY `uk_bcr_request_key` (`request_key`),
  UNIQUE KEY `uk_bcr_convert_key` (`convert_request_key`),
  KEY `idx_bcr_status_branch_created` (`status`,`branch_id`,`created_at`),
  KEY `idx_bcr_phone_branch_date` (`guest_phone`,`branch_id`,`preferred_date`,`preferred_session`,`status`),
  KEY `idx_bcr_handler_status` (`handled_by_user_id`,`status`,`updated_at`),
  KEY `idx_bcr_branch_created` (`branch_id`,`created_at`),
  KEY `FK22lviod08tp0bmf7xlrr37lua` (`converted_appointment_id`),
  KEY `FK7i2nm55ek3qp4vfoau9ccjdwm` (`preferred_doctor_id`),
  KEY `FKl8hkgbk02t0jd8veh46xblxjl` (`service_id`),
  CONSTRAINT `FK22lviod08tp0bmf7xlrr37lua` FOREIGN KEY (`converted_appointment_id`) REFERENCES `appointments` (`appointment_id`),
  CONSTRAINT `FK33pgsxfydrbrh155dwa1uak86` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`),
  CONSTRAINT `FK7i2nm55ek3qp4vfoau9ccjdwm` FOREIGN KEY (`preferred_doctor_id`) REFERENCES `staff_profiles` (`staff_id`),
  CONSTRAINT `FKcplgwj3fnj0l012ja3xkptafs` FOREIGN KEY (`handled_by_user_id`) REFERENCES `users` (`user_id`),
  CONSTRAINT `FKl8hkgbk02t0jd8veh46xblxjl` FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `booking_consultation_requests`
--

LOCK TABLES `booking_consultation_requests` WRITE;
/*!40000 ALTER TABLE `booking_consultation_requests` DISABLE KEYS */;
/*!40000 ALTER TABLE `booking_consultation_requests` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `branch_bank_accounts`
--

DROP TABLE IF EXISTS `branch_bank_accounts`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `branch_bank_accounts` (
  `account_id` bigint NOT NULL AUTO_INCREMENT,
  `branch_id` bigint NOT NULL,
  `bank_bin` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'Mã BIN ngân hàng VietQR (VD: 970436)',
  `bank_name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'Tên ngân hàng (VD: Vietcombank)',
  `bank_short_name` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'Tên viết tắt (VD: VCB, MB, TCB)',
  `account_number` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'Số tài khoản ngân hàng',
  `account_holder_name` varchar(150) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'Tên chủ tài khoản (in hoa không dấu)',
  `is_default` tinyint(1) NOT NULL DEFAULT '0' COMMENT 'Tối đa 1 tài khoản mặc định/chi nhánh',
  `is_active` tinyint(1) NOT NULL DEFAULT '1' COMMENT 'Trạng thái hoạt động',
  `notes` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'Ghi chú',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
  `default_branch_id` bigint GENERATED ALWAYS AS ((case when (`is_default` = 1) then `branch_id` else NULL end)) STORED,
  PRIMARY KEY (`account_id`),
  UNIQUE KEY `uk_bba_default_branch` (`default_branch_id`),
  KEY `idx_bba_branch_active` (`branch_id`,`is_active`),
  CONSTRAINT `fk_bba_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT
) ENGINE=InnoDB AUTO_INCREMENT=8 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `branch_bank_accounts`
--

LOCK TABLES `branch_bank_accounts` WRITE;
/*!40000 ALTER TABLE `branch_bank_accounts` DISABLE KEYS */;
INSERT INTO `branch_bank_accounts` (`account_id`, `branch_id`, `bank_bin`, `bank_name`, `bank_short_name`, `account_number`, `account_holder_name`, `is_default`, `is_active`, `notes`, `created_at`, `updated_at`) VALUES (6,1,'970422','MBBank (Quân đội)','MB','0394151684','HOANG QUANG HUY',1,1,'','2026-11-19 09:52:00','2026-11-19 09:52:00'),(7,499,'970422','MBBank (Quân đội)','MB','0394151684','NHA KHOA CUONG VIET',1,1,'','2026-11-28 16:16:36','2026-11-28 16:16:36');
/*!40000 ALTER TABLE `branch_bank_accounts` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `branch_inventory`
--

DROP TABLE IF EXISTS `branch_inventory`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `branch_inventory` (
  `inventory_id` bigint NOT NULL AUTO_INCREMENT,
  `branch_id` bigint NOT NULL,
  `material_id` bigint NOT NULL,
  `current_stock` decimal(12,3) NOT NULL DEFAULT '0.000',
  `last_updated` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`inventory_id`),
  UNIQUE KEY `uk_bi` (`branch_id`,`material_id`),
  KEY `fk_bi_mat` (`material_id`),
  CONSTRAINT `fk_bi_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_bi_mat` FOREIGN KEY (`material_id`) REFERENCES `materials` (`material_id`) ON DELETE RESTRICT
) ENGINE=InnoDB AUTO_INCREMENT=69 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Tồn kho tức thời tại chi nhánh';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `branch_inventory`
--

LOCK TABLES `branch_inventory` WRITE;
/*!40000 ALTER TABLE `branch_inventory` DISABLE KEYS */;
INSERT INTO `branch_inventory` VALUES (1,1,1023,50.000,'2026-10-29 10:39:29'),(2,1,1,18.000,'2026-11-12 19:34:05'),(3,2,1,25.000,'2026-11-12 19:34:05'),(4,2,3,12.000,'2026-11-12 19:34:05'),(5,2,6,50.000,'2026-11-12 19:34:05'),(6,498,1797,0.000,'2026-11-28 11:20:50'),(7,2,1797,0.000,'2026-11-28 11:20:50'),(8,1,1797,0.000,'2026-11-28 11:20:50'),(9,498,1789,0.000,'2026-11-28 11:20:50'),(10,2,1789,0.000,'2026-11-28 11:20:50'),(11,1,1789,0.000,'2026-11-28 11:20:50'),(12,498,1785,0.000,'2026-11-28 11:20:50'),(13,2,1785,0.000,'2026-11-28 11:20:50'),(14,1,1785,0.000,'2026-11-28 11:20:50'),(15,498,1791,0.000,'2026-11-28 11:20:50'),(16,2,1791,0.000,'2026-11-28 11:20:50'),(17,1,1791,0.000,'2026-11-28 11:20:50'),(18,498,1792,0.000,'2026-11-28 11:20:50'),(19,2,1792,0.000,'2026-11-28 11:20:50'),(20,1,1792,0.000,'2026-11-28 11:20:50'),(21,498,1796,0.000,'2026-11-28 11:20:50'),(22,2,1796,0.000,'2026-11-28 11:20:50'),(23,1,1796,0.000,'2026-11-28 11:20:50'),(24,498,1786,0.000,'2026-11-28 11:20:50'),(25,2,1786,0.000,'2026-11-28 11:20:50'),(26,1,1786,0.000,'2026-11-28 11:20:50'),(27,498,1798,0.000,'2026-11-28 11:20:50'),(28,2,1798,0.000,'2026-11-28 11:20:50'),(29,1,1798,0.000,'2026-11-28 11:20:50'),(30,498,1788,0.000,'2026-11-28 11:20:50'),(31,2,1788,0.000,'2026-11-28 11:20:50'),(32,1,1788,0.000,'2026-11-28 11:20:50'),(33,498,1793,0.000,'2026-11-28 11:20:50'),(34,2,1793,0.000,'2026-11-28 11:20:50'),(35,1,1793,0.000,'2026-11-28 11:20:50'),(36,498,1790,0.000,'2026-11-28 11:20:50'),(37,2,1790,0.000,'2026-11-28 11:20:50'),(38,1,1790,0.000,'2026-11-28 11:20:50'),(39,498,1795,0.000,'2026-11-28 11:20:50'),(40,2,1795,0.000,'2026-11-28 11:20:50'),(41,1,1795,0.000,'2026-11-28 11:20:50'),(42,498,1784,0.000,'2026-11-28 11:20:50'),(43,2,1784,0.000,'2026-11-28 11:20:50'),(44,1,1784,0.000,'2026-11-28 11:20:50'),(45,498,1787,0.000,'2026-11-28 11:20:50'),(46,2,1787,0.000,'2026-11-28 11:20:50'),(47,1,1787,0.000,'2026-11-28 11:20:50'),(48,498,1023,0.000,'2026-11-28 11:20:50'),(49,2,1023,0.000,'2026-11-28 11:20:50'),(50,498,1794,0.000,'2026-11-28 11:20:50'),(51,2,1794,0.000,'2026-11-28 11:20:50'),(52,1,1794,0.000,'2026-11-28 11:20:50'),(53,499,1797,0.000,'2026-11-28 17:22:24'),(54,499,1789,0.000,'2026-11-28 17:22:24'),(55,499,1785,0.000,'2026-11-28 17:22:24'),(56,499,1791,0.000,'2026-11-28 17:22:24'),(57,499,1792,0.000,'2026-11-28 17:22:24'),(58,499,1796,0.000,'2026-11-28 17:22:24'),(59,499,1786,0.000,'2026-11-28 17:22:24'),(60,499,1798,0.000,'2026-11-28 17:22:24'),(61,499,1788,0.000,'2026-11-28 17:22:24'),(62,499,1793,0.000,'2026-11-28 17:22:24'),(63,499,1790,0.000,'2026-11-28 17:22:24'),(64,499,1795,0.000,'2026-11-28 17:22:24'),(65,499,1784,0.000,'2026-11-28 17:22:24'),(66,499,1787,0.000,'2026-11-28 17:22:24'),(67,499,1023,0.000,'2026-11-28 17:22:24'),(68,499,1794,0.000,'2026-11-28 17:22:24');
/*!40000 ALTER TABLE `branch_inventory` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `branch_room_transition_rules`
--

DROP TABLE IF EXISTS `branch_room_transition_rules`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `branch_room_transition_rules` (
  `rule_id` bigint NOT NULL AUTO_INCREMENT,
  `active_guard` tinyint DEFAULT NULL,
  `from_floor_label` varchar(50) DEFAULT NULL,
  `is_active` bit(1) NOT NULL,
  `rule_scope` enum('DIFF_FLOOR','SAME_FLOOR_DIFF_ROOM','SPECIFIC_PAIR') NOT NULL,
  `rule_signature` varchar(150) NOT NULL,
  `to_floor_label` varchar(50) DEFAULT NULL,
  `travel_buffer_minutes` int NOT NULL,
  `branch_id` bigint NOT NULL,
  `from_room_id` bigint DEFAULT NULL,
  `to_room_id` bigint DEFAULT NULL,
  PRIMARY KEY (`rule_id`),
  UNIQUE KEY `uk_transition_rule_active` (`rule_signature`,`active_guard`),
  KEY `idx_transition_branch_scope` (`branch_id`,`rule_scope`,`is_active`),
  KEY `FKnyhsbq1jidtdr88ejcl0i70h1` (`from_room_id`),
  KEY `FKojy6ew4cikmidv5mby974c6gg` (`to_room_id`),
  CONSTRAINT `FK64w7pfp9m0055jpf9k4cu15sv` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`),
  CONSTRAINT `FKnyhsbq1jidtdr88ejcl0i70h1` FOREIGN KEY (`from_room_id`) REFERENCES `rooms` (`room_id`),
  CONSTRAINT `FKojy6ew4cikmidv5mby974c6gg` FOREIGN KEY (`to_room_id`) REFERENCES `rooms` (`room_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `branch_room_transition_rules`
--

LOCK TABLES `branch_room_transition_rules` WRITE;
/*!40000 ALTER TABLE `branch_room_transition_rules` DISABLE KEYS */;
/*!40000 ALTER TABLE `branch_room_transition_rules` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `branch_tax_configs`
--

DROP TABLE IF EXISTS `branch_tax_configs`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `branch_tax_configs` (
  `config_id` bigint NOT NULL AUTO_INCREMENT,
  `cit_rate` decimal(5,2) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `effective_from` date NOT NULL,
  `effective_to` date DEFAULT NULL,
  `entity_type` varchar(30) NOT NULL,
  `legal_reference` varchar(255) DEFAULT NULL,
  `medicine_tax_rate` decimal(5,2) DEFAULT NULL,
  `notes` varchar(500) DEFAULT NULL,
  `service_tax_rate` decimal(5,2) DEFAULT NULL,
  `tax_regime` varchar(30) NOT NULL,
  `branch_id` bigint NOT NULL,
  PRIMARY KEY (`config_id`),
  KEY `idx_btc_branch_dates` (`branch_id`,`effective_from`,`effective_to`),
  CONSTRAINT `FKj1g4a7fgfn2qf105gjiy5v5kh` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `branch_tax_configs`
--

LOCK TABLES `branch_tax_configs` WRITE;
/*!40000 ALTER TABLE `branch_tax_configs` DISABLE KEYS */;
INSERT INTO `branch_tax_configs` VALUES (1,20.00,'2026-11-12 19:34:05.000000','2026-01-01',NULL,'ENTERPRISE','Thông tư 78/2014/TT-BTC',0.50,'Cấu hình thuế mặc định chi nhánh',2.00,'CIT_STANDARD',1),(2,20.00,'2026-11-12 19:34:05.000000','2026-01-01',NULL,'ENTERPRISE','Thông tư 78/2014/TT-BTC',0.50,'Cấu hình thuế mặc định chi nhánh',2.00,'CIT_STANDARD',2),(3,20.00,'2026-11-12 19:34:05.000000','2026-01-01',NULL,'ENTERPRISE','Thông tư 78/2014/TT-BTC',0.50,'Cấu hình thuế mặc định chi nhánh',2.00,'CIT_STANDARD',498);
/*!40000 ALTER TABLE `branch_tax_configs` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `branches`
--

DROP TABLE IF EXISTS `branches`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `branches` (
  `branch_id` bigint NOT NULL AUTO_INCREMENT,
  `branch_code` varchar(30) NOT NULL,
  `branch_name` varchar(150) NOT NULL,
  `address` varchar(255) NOT NULL,
  `phone` varchar(20) DEFAULT NULL,
  `email` varchar(100) DEFAULT NULL,
  `tax_code` varchar(20) DEFAULT NULL,
  `manager_user_id` bigint DEFAULT NULL,
  `opening_time` time NOT NULL DEFAULT '08:00:00',
  `closing_time` time NOT NULL DEFAULT '20:00:00',
  `working_days` varchar(20) NOT NULL DEFAULT '2,3,4,5,6,7,CN',
  `allowed_ip_range` varchar(255) DEFAULT NULL COMMENT 'Dải IP / SSID wifi được phép chấm công',
  `tv_config_json` json DEFAULT NULL COMMENT 'Cấu hình hiển thị màn hình TV gọi số',
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `image_url` varchar(500) DEFAULT NULL,
  `resource_engine_enabled` bit(1) NOT NULL,
  PRIMARY KEY (`branch_id`),
  UNIQUE KEY `uk_branches_branch_code` (`branch_code`),
  KEY `FKnbmlh9rkd94g98bqbawmysfk1` (`manager_user_id`),
  CONSTRAINT `FKnbmlh9rkd94g98bqbawmysfk1` FOREIGN KEY (`manager_user_id`) REFERENCES `users` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=500 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Chi nhánh phòng khám';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `branches`
--

LOCK TABLES `branches` WRITE;
/*!40000 ALTER TABLE `branches` DISABLE KEYS */;
INSERT INTO `branches` VALUES (1,'CN01','Cơ sở Quận 1','123 Nguyễn Trãi, Quận 1, TP.HCM','0901234567','cs1@dentalclinic.com',NULL,NULL,'08:00:00','23:59:00','2,3,4,5,6,7,CN',NULL,NULL,1,'2026-10-19 17:50:45','2026-11-08 20:31:54',NULL,_binary '\0'),(2,'CN02','Cơ sở Đống Đa','456 Láng Hạ, Đống Đa, Hà Nội','0907654321','cs2@dentalclinic.com',NULL,NULL,'08:00:00','23:59:00','2,3,4,5,6,7,CN',NULL,NULL,1,'2026-10-19 17:50:45','2026-11-08 20:31:54',NULL,_binary '\0'),(498,'CN03','Cơ sở Cầu Giấy','88 Trần Thái Tông, Cầu Giấy, Hà Nội','0908889999','cs3@dentalclinic.com','0103000333',NULL,'08:00:00','20:00:00','2,3,4,5,6,7',NULL,NULL,1,'2026-11-12 19:34:05','2026-11-12 19:34:05',NULL,_binary '\0'),(499,'CN04','Cơ sở Hòa Lạc','123 chợ hòa lạc, hà nội','0394151684','hoanghuy162k3@gmail.com','0232451544523',4,'08:00:00','20:00:00','2,3,4,5,6,7,CN',NULL,NULL,1,'2026-11-28 16:15:58','2026-11-28 16:15:58','/uploads/images/branch_e68b15cc6d10.jpg',_binary '\0');
/*!40000 ALTER TABLE `branches` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `chat_conversation_user_states`
--

DROP TABLE IF EXISTS `chat_conversation_user_states`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `chat_conversation_user_states` (
  `state_id` bigint NOT NULL AUTO_INCREMENT,
  `cleared_at` datetime(6) DEFAULT NULL,
  `conversation_id` bigint NOT NULL,
  `last_read_at` datetime(6) DEFAULT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`state_id`),
  UNIQUE KEY `uk_chat_conv_user_state` (`conversation_id`,`user_id`),
  KEY `idx_ccus_user` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `chat_conversation_user_states`
--

LOCK TABLES `chat_conversation_user_states` WRITE;
/*!40000 ALTER TABLE `chat_conversation_user_states` DISABLE KEYS */;
INSERT INTO `chat_conversation_user_states` VALUES (1,NULL,1,'2026-11-28 22:11:03.127941',4);
/*!40000 ALTER TABLE `chat_conversation_user_states` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `chat_conversations`
--

DROP TABLE IF EXISTS `chat_conversations`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `chat_conversations` (
  `conversation_id` bigint NOT NULL AUTO_INCREMENT,
  `profile_id` bigint DEFAULT NULL,
  `user_id` bigint DEFAULT NULL,
  `channel` enum('MOBILE_APP','WEB_WIDGET','ZALO') NOT NULL,
  `status` enum('BOT_HANDLING','CLOSED','STAFF_HANDLING') NOT NULL,
  `assigned_staff_id` bigint DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `last_message_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `branch_id` bigint DEFAULT NULL,
  `recipient_user_id` bigint DEFAULT NULL,
  PRIMARY KEY (`conversation_id`),
  KEY `fk_conv_profile` (`profile_id`),
  KEY `fk_conv_user` (`user_id`),
  KEY `fk_conv_staff` (`assigned_staff_id`),
  KEY `FKoe92hmo793auaj14j6pgv0my1` (`branch_id`),
  KEY `FKpyg4pgexjvudfxw12sv86adb5` (`recipient_user_id`),
  CONSTRAINT `fk_conv_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_conv_staff` FOREIGN KEY (`assigned_staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_conv_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL,
  CONSTRAINT `FKoe92hmo793auaj14j6pgv0my1` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`),
  CONSTRAINT `FKpyg4pgexjvudfxw12sv86adb5` FOREIGN KEY (`recipient_user_id`) REFERENCES `users` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `chat_conversations`
--

LOCK TABLES `chat_conversations` WRITE;
/*!40000 ALTER TABLE `chat_conversations` DISABLE KEYS */;
INSERT INTO `chat_conversations` VALUES (1,16,265,'WEB_WIDGET','STAFF_HANDLING',11,'2026-11-12 19:34:06','2026-11-12 19:34:06',1,NULL);
/*!40000 ALTER TABLE `chat_conversations` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `chat_handover_logs`
--

DROP TABLE IF EXISTS `chat_handover_logs`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `chat_handover_logs` (
  `handover_id` bigint NOT NULL AUTO_INCREMENT,
  `conversation_id` bigint NOT NULL,
  `from_type` enum('BOT','DOCTOR','RECEPTIONIST') NOT NULL,
  `from_staff_id` bigint DEFAULT NULL,
  `to_role` enum('DOCTOR','RECEPTIONIST') NOT NULL,
  `to_staff_id` bigint DEFAULT NULL,
  `handover_reason` varchar(500) DEFAULT NULL,
  `handed_over_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`handover_id`),
  KEY `fk_chl_conv` (`conversation_id`),
  KEY `fk_chl_from_staff` (`from_staff_id`),
  KEY `fk_chl_to_staff` (`to_staff_id`),
  CONSTRAINT `fk_chl_conv` FOREIGN KEY (`conversation_id`) REFERENCES `chat_conversations` (`conversation_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_chl_from_staff` FOREIGN KEY (`from_staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_chl_to_staff` FOREIGN KEY (`to_staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Lịch sử chuyển giao hội thoại Chatbot/Tư vấn (FT45/UC-27)';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `chat_handover_logs`
--

LOCK TABLES `chat_handover_logs` WRITE;
/*!40000 ALTER TABLE `chat_handover_logs` DISABLE KEYS */;
INSERT INTO `chat_handover_logs` VALUES (1,1,'BOT',NULL,'RECEPTIONIST',11,'Khách hàng yêu cầu đặt lịch tái khám trực tiếp với nhân viên','2026-11-12 19:34:06');
/*!40000 ALTER TABLE `chat_handover_logs` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `chat_message_user_states`
--

DROP TABLE IF EXISTS `chat_message_user_states`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `chat_message_user_states` (
  `state_id` bigint NOT NULL AUTO_INCREMENT,
  `conversation_id` bigint NOT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  `is_deleted` bit(1) NOT NULL,
  `is_read` bit(1) NOT NULL,
  `message_id` bigint NOT NULL,
  `read_at` datetime(6) DEFAULT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`state_id`),
  UNIQUE KEY `uk_chat_msg_user_state` (`message_id`,`user_id`),
  KEY `idx_cmus_conv_user` (`conversation_id`,`user_id`),
  KEY `idx_cmus_user_read` (`user_id`,`is_read`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `chat_message_user_states`
--

LOCK TABLES `chat_message_user_states` WRITE;
/*!40000 ALTER TABLE `chat_message_user_states` DISABLE KEYS */;
INSERT INTO `chat_message_user_states` VALUES (1,1,NULL,_binary '\0',_binary '',1,'2026-11-28 22:11:03.127941',4);
/*!40000 ALTER TABLE `chat_message_user_states` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `chat_messages`
--

DROP TABLE IF EXISTS `chat_messages`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `chat_messages` (
  `message_id` bigint NOT NULL AUTO_INCREMENT,
  `conversation_id` bigint NOT NULL,
  `sender_type` enum('BOT','PATIENT','STAFF') NOT NULL,
  `sender_id` bigint DEFAULT NULL,
  `message_text` text NOT NULL,
  `is_read` tinyint(1) NOT NULL DEFAULT '0',
  `sent_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `edited_at` datetime(6) DEFAULT NULL,
  `is_edited` bit(1) DEFAULT NULL,
  `is_recalled` bit(1) DEFAULT NULL,
  `recalled_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`message_id`),
  KEY `fk_msg_conv` (`conversation_id`),
  CONSTRAINT `fk_msg_conv` FOREIGN KEY (`conversation_id`) REFERENCES `chat_conversations` (`conversation_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `chat_messages`
--

LOCK TABLES `chat_messages` WRITE;
/*!40000 ALTER TABLE `chat_messages` DISABLE KEYS */;
INSERT INTO `chat_messages` VALUES (1,1,'PATIENT',265,'Em muốn hỏi lịch tái khám cắt chỉ cuối tuần này còn trống giờ sáng không ạ?',1,'2026-11-12 19:34:06',NULL,NULL,NULL,NULL);
/*!40000 ALTER TABLE `chat_messages` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `clinic_equipments`
--

DROP TABLE IF EXISTS `clinic_equipments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `clinic_equipments` (
  `equipment_id` bigint NOT NULL AUTO_INCREMENT,
  `allocation_mode` enum('BRANCH_SHARED','FIXED_ROOM') NOT NULL,
  `device_serial_number` varchar(100) DEFAULT NULL,
  `equipment_code` varchar(30) NOT NULL,
  `equipment_name` varchar(150) NOT NULL,
  `equipment_type` enum('CONE_BEAM','IMPLANT_MOTOR','LASER','OTHER','SCANNER','XRAY') NOT NULL,
  `status` enum('ACTIVE','INACTIVE','MAINTENANCE','PENDING_VERIFICATION') NOT NULL,
  `branch_id` bigint NOT NULL,
  `current_room_id` bigint DEFAULT NULL,
  `fixed_room_id` bigint DEFAULT NULL,
  PRIMARY KEY (`equipment_id`),
  UNIQUE KEY `uk_equip_branch_code` (`branch_id`,`equipment_code`),
  UNIQUE KEY `uk_equip_serial` (`device_serial_number`),
  KEY `idx_equip_branch_mode_status` (`branch_id`,`allocation_mode`,`status`),
  KEY `FKiqa6llaxwibb0vixh7em411xv` (`current_room_id`),
  KEY `FKfhe0xtp9ayxvaqqwe5pu9jout` (`fixed_room_id`),
  CONSTRAINT `FKdqfq55xm8ulfq6fgnyfh7vmpo` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`),
  CONSTRAINT `FKfhe0xtp9ayxvaqqwe5pu9jout` FOREIGN KEY (`fixed_room_id`) REFERENCES `rooms` (`room_id`),
  CONSTRAINT `FKiqa6llaxwibb0vixh7em411xv` FOREIGN KEY (`current_room_id`) REFERENCES `rooms` (`room_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `clinic_equipments`
--

LOCK TABLES `clinic_equipments` WRITE;
/*!40000 ALTER TABLE `clinic_equipments` DISABLE KEYS */;
/*!40000 ALTER TABLE `clinic_equipments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `clinical_examinations`
--

DROP TABLE IF EXISTS `clinical_examinations`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `clinical_examinations` (
  `exam_id` bigint NOT NULL AUTO_INCREMENT,
  `visit_id` bigint NOT NULL,
  `profile_id` bigint NOT NULL,
  `doctor_id` bigint NOT NULL,
  `chief_complaint` varchar(500) NOT NULL,
  `history_illness` text,
  `vital_signs_json` json DEFAULT NULL COMMENT 'Huyết áp, nhịp tim...',
  `extraoral_exam` text COMMENT 'Khám ngoài mặt',
  `intraoral_exam` text COMMENT 'Khám trong miệng, nướu',
  `periodontal_status` text COMMENT 'Tình trạng nha chu',
  `odontogram_chart_json` json DEFAULT NULL COMMENT 'Sơ đồ hình ảnh 32 răng (Odontogram)',
  `summary_assessment` text,
  `exam_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`exam_id`),
  UNIQUE KEY `uk_exam_visit` (`visit_id`),
  KEY `fk_ce_profile` (`profile_id`),
  KEY `fk_ce_doctor` (`doctor_id`),
  CONSTRAINT `fk_ce_doctor` FOREIGN KEY (`doctor_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_ce_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_ce_visit` FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=52 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Phiếu khám lâm sàng & Sơ đồ răng';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `clinical_examinations`
--

LOCK TABLES `clinical_examinations` WRITE;
/*!40000 ALTER TABLE `clinical_examinations` DISABLE KEYS */;
INSERT INTO `clinical_examinations` VALUES (1,1,1,1,'Triệu chứng mẫu 1: Đau nhức răng',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-10-23 02:18:25'),(2,15,15,1,'Khám và điều trị tại ghế theo yêu cầu',NULL,NULL,'NORMAL','MEDIUM','GINGIVITIS',NULL,NULL,'2026-11-02 22:14:40'),(3,16,15,8,'Dữ liệu test: khám răng để kiểm tra luồng lập hóa đơn, Đau nhức khi ăn nhai, Chảy máu chân răng, Khám định kỳ & Lấy cao răng, Tư vấn cấy ghép Implant, Ê buốt nóng lạnh',NULL,NULL,'NORMAL','MEDIUM','HEALTHY',NULL,NULL,'2026-11-06 18:41:12'),(4,17,2,8,'test2',NULL,NULL,'NORMAL','MEDIUM','HEALTHY',NULL,NULL,'2026-11-06 19:56:00'),(5,18,15,8,'không',NULL,NULL,'NORMAL','MEDIUM','HEALTHY',NULL,NULL,'2026-11-08 15:02:17'),(6,19,1,8,'Dữ liệu test: khám răng để kiểm tra luồng lập hóa đơn',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-08 20:43:18'),(7,20,2,8,'1, Đau nhức khi ăn nhai, Ê buốt nóng lạnh',NULL,NULL,'NORMAL','MEDIUM','HEALTHY',NULL,NULL,'2026-11-08 22:09:13'),(8,21,14,8,'1',NULL,NULL,'NORMAL','MEDIUM','HEALTHY',NULL,NULL,'2026-11-08 22:32:51'),(9,22,14,8,'lươt 2',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-09 14:46:27'),(10,23,16,9,'Đau nhức răng khôn R48 mọc lệch','Khởi phát cách đây 3 ngày, đau âm ỉ tăng về đêm','{\"heartRate\": 76, \"temperature\": 36.6, \"bloodPressure\": \"120/75\"}','Mặt cân đối, hạch ngoại vi không sưng đau','Lỗ sâu mặt nhai R36 hoặc lợi trùm R48 sưng đỏ nhẹ','Vôi răng độ I, nướu viền hồng nhạt','{\"48\": {\"status\": \"IMPACTED\"}}','Chẩn đoán lâm sàng hoàn tất, tiến hành thủ thuật theo phác đồ.','2026-11-12 19:34:05'),(11,24,17,10,'Ê buốt răng hàm R36 khi uống lạnh','Khởi phát cách đây 3 ngày, đau âm ỉ tăng về đêm','{\"heartRate\": 76, \"temperature\": 36.6, \"bloodPressure\": \"120/75\"}','Mặt cân đối, hạch ngoại vi không sưng đau','Lỗ sâu mặt nhai R36 hoặc lợi trùm R48 sưng đỏ nhẹ','Vôi răng độ I, nướu viền hồng nhạt','{\"48\": {\"status\": \"IMPACTED\"}}','Chẩn đoán lâm sàng hoàn tất, tiến hành thủ thuật theo phác đồ.','2026-11-12 19:34:05'),(12,30,14,8,'123',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-13 19:52:51'),(13,31,16,9,'Tái khám cắt chỉ sau nhổ răng',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-13 19:59:16'),(14,32,2,8,'123',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-13 20:11:34'),(15,33,15,8,'123',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-13 20:30:38'),(16,34,19,8,'chỉnh nha',NULL,NULL,'NORMAL','MEDIUM','HEALTHY',NULL,NULL,'2026-11-14 11:33:54'),(17,35,2,8,'j',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-14 16:39:47'),(18,36,14,8,'q',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-14 16:41:10'),(19,37,18,8,'1',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-20 09:19:49'),(20,38,17,8,'2',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-20 09:20:07'),(21,39,5,16,'3',NULL,NULL,'NORMAL','MEDIUM','HEALTHY',NULL,'Chẩn đoán chính: K02.0 - Sâu men răng','2026-11-20 12:34:46'),(22,40,9,16,'4',NULL,NULL,NULL,NULL,NULL,NULL,'4','2026-11-20 12:36:41'),(23,41,6,8,'h',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-20 13:59:35'),(24,42,1,8,'5',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-20 14:00:14'),(25,43,4,16,'3',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-20 14:04:47'),(26,44,2,16,'6',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-20 14:05:02'),(27,45,19,8,'u',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-20 14:07:44'),(28,46,18,8,'3',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-21 15:15:14'),(29,47,20,16,'2',NULL,NULL,NULL,NULL,NULL,NULL,'Thủ thuật thực hiện: Bọc răng sứ Zirconia cao cấp, Chụp X-quang quanh chóp (Periapical)','2026-11-21 15:15:18'),(30,48,2,8,'5',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-21 15:21:15'),(31,49,20,16,'1',NULL,NULL,NULL,NULL,NULL,NULL,'Thủ thuật thực hiện: testtest1','2026-11-22 08:11:23'),(32,50,21,17,'Gắn mão sứ bảo vệ răng 16 sau điều trị nội nha','Răng 16 đã hoàn tất điều trị tủy 1 tuần trước, không còn đau nhức.','{\"heartRate\": 75, \"temperature\": 36.6, \"bloodPressure\": \"120/75\"}','Mặt cân đối, hạch ngoại vi không sưng đau.','Cùi răng 16 hoàn thiện bờ vai rõ, nướu xung quanh hồng hào, gõ dọc không đau.','Mô nha chu ổn định.','{\"16\": {\"note\": \"Đã mài cùi chờ thử & gắn mão Zirconia\", \"status\": \"CROWN\"}}','Chỉ định thử & gắn mão toàn sứ Zirconia R16.','2026-11-22 07:46:14'),(33,51,22,18,'Đau nhức răng hàm dưới trái R36 khi ăn nhai','Đau tự phát về đêm 2 ngày nay, ê buốt kéo dài.','{\"heartRate\": 75, \"temperature\": 36.6, \"bloodPressure\": \"120/75\"}','Mặt cân đối, hạch ngoại vi không sưng đau.','Lỗ sâu lớn mặt nhai R36 sát buồng tủy, gõ dọc đau nhẹ.','Mô nha chu ổn định.','{\"36\": {\"note\": \"Viêm tủy không hồi phục\", \"status\": \"PULPITIS\"}}','Chẩn đoán K04.0 Viêm tủy cấp R36. Chỉ định Combo Điều trị tủy & Bọc mão sứ.','2026-11-22 07:46:14'),(34,52,23,17,'Viêm lợi trùm răng khôn hàm dưới phải R48','Sưng đau vùng góc hàm phải tái phát nhiều lần.','{\"heartRate\": 75, \"temperature\": 36.6, \"bloodPressure\": \"120/75\"}','Mặt cân đối, hạch ngoại vi không sưng đau.','R48 mọc kẹt bán phần, lợi trùm phù nề nhẹ.','Mô nha chu ổn định.','{\"48\": {\"note\": \"Mọc lệch 90 độ sát ống thần kinh\", \"status\": \"IMPACTED\"}}','Chẩn đoán K01.1 R48 mọc ngầm lệch ngang. Chỉ định tiểu phẫu nhổ R48.','2026-11-22 07:46:14'),(35,53,24,17,'Tư vấn niềng răng chỉnh nha toàn hàm do chen chúc khớp cắn lệch','Muốn cải thiện thẩm mỹ nụ cười và khớp cắn.','{\"heartRate\": 75, \"temperature\": 36.6, \"bloodPressure\": \"120/75\"}','Mặt cân đối, hạch ngoại vi không sưng đau.','Răng cửa hàm trên và dưới chen chúc trung bình, tương quan hạng I.','Mô nha chu ổn định.','{\"14\": {\"note\": \"Chen chúc cung hàm\", \"status\": \"MALOCCLUSION\"}}','Chẩn đoán K07.3 Lệch lạc vị trí răng. Lập phác đồ Niềng răng mắc cài 4 bước.','2026-11-22 07:46:14'),(39,57,16,16,'3',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-22 11:22:28'),(40,58,4,8,'f',NULL,NULL,NULL,NULL,NULL,NULL,'Thủ thuật thực hiện: Nhổ răng vĩnh viễn, Chụp X-quang quanh chóp (Periapical)','2026-11-25 22:30:26'),(41,59,6,9,'g',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-25 22:34:53'),(42,60,30,8,'h',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-26 10:53:50'),(43,61,2,8,'đau cổ',NULL,NULL,'NORMAL','MEDIUM','HEALTHY',NULL,'Chẩn đoán chính: K01.1 - Răng khôn mọc kẹt / mọc ngầm. Thủ thuật thực hiện: Chụp X-quang quanh chóp (Periapical)','2026-11-28 16:06:38'),(44,62,33,24,'Khám và điều trị tại ghế theo yêu cầu',NULL,NULL,NULL,NULL,NULL,NULL,'Bệnh nhân hợp tác tốt, đã hoàn tất lấy cao răng và trám răng 46. Dặn tái khám sau 6 tháng.','2026-11-28 16:29:26'),(45,63,37,24,'Khám và điều trị tại ghế theo yêu cầu',NULL,NULL,NULL,NULL,NULL,NULL,'Điều trị tủy răng 25 hoàn tất, đã hàn phục hồi. Hẹn tái khám kiểm tra sau 2 tuần.','2026-11-28 16:29:26'),(46,64,34,25,'Khám và điều trị tại ghế theo yêu cầu',NULL,NULL,NULL,NULL,NULL,NULL,'Đã trám thẩm mỹ răng 16, khớp cắn ổn định, không cộm.','2026-11-28 16:29:27'),(47,65,35,26,'Khám và điều trị tại ghế theo yêu cầu',NULL,NULL,NULL,NULL,NULL,NULL,'Đã vệ sinh cao răng toàn hàm, hướng dẫn vệ sinh răng miệng và dùng chỉ nha khoa.','2026-11-28 16:29:27'),(48,66,36,27,'Khám và điều trị tại ghế theo yêu cầu',NULL,NULL,NULL,NULL,NULL,NULL,'Hoàn tất điều trị nội nha răng 36 và trám phục hồi. Dặn theo dõi và hẹn kiểm tra sau 1 tuần.','2026-11-28 16:29:28'),(49,68,38,26,'khám răng',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-28 16:47:24'),(50,69,40,24,'khám răng',NULL,NULL,'NORMAL','MEDIUM','HEALTHY',NULL,NULL,'2026-11-28 17:23:40'),(51,70,18,8,'28-11',NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-28 18:00:04');
/*!40000 ALTER TABLE `clinical_examinations` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `clinical_photos`
--

DROP TABLE IF EXISTS `clinical_photos`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `clinical_photos` (
  `photo_id` bigint NOT NULL AUTO_INCREMENT,
  `profile_id` bigint NOT NULL,
  `visit_id` bigint DEFAULT NULL,
  `performed_id` bigint DEFAULT NULL,
  `photo_stage` enum('AFTER','BEFORE','DURING') NOT NULL,
  `photo_category` enum('EXTRAORAL','INTRAORAL','OCCLUSAL','OTHER','SMILE') NOT NULL,
  `image_url` varchar(500) NOT NULL,
  `caption` varchar(255) DEFAULT NULL,
  `captured_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`photo_id`),
  KEY `fk_cp_profile` (`profile_id`),
  KEY `fk_cp_visit` (`visit_id`),
  KEY `fk_cp_ps` (`performed_id`),
  CONSTRAINT `fk_cp_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_cp_ps` FOREIGN KEY (`performed_id`) REFERENCES `performed_services` (`performed_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_cp_visit` FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=19 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Ảnh chụp lâm sàng răng miệng';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `clinical_photos`
--

LOCK TABLES `clinical_photos` WRITE;
/*!40000 ALTER TABLE `clinical_photos` DISABLE KEYS */;
INSERT INTO `clinical_photos` VALUES (1,1,NULL,NULL,'BEFORE','SMILE','/uploads/clinical_photos/demo_smile_before.jpg','Ảnh nụ cười trước điều trị - Răng 21 mẻ góc cắn, xỉn màu men','2026-10-24 08:16:43'),(2,1,NULL,NULL,'BEFORE','INTRAORAL','/uploads/clinical_photos/demo_intraoral_before.jpg','Ảnh trong miệng trước can thiệp - Cận cảnh khuyết hổng men ngà răng 21','2026-10-24 08:16:43'),(3,1,NULL,NULL,'AFTER','SMILE','/uploads/clinical_photos/demo_smile_after.jpg','Ảnh nụ cười sau điều trị - Hoàn tất bọc sứ Cercon HT trắng sáng tự nhiên','2026-10-24 08:16:43'),(4,1,NULL,NULL,'AFTER','INTRAORAL','/uploads/clinical_photos/demo_intraoral_after.jpg','Ảnh trong miệng sau phục hình - Răng sứ sát khít viền nướu, chuẩn khớp cắn','2026-10-24 08:16:43'),(5,2,NULL,NULL,'BEFORE','SMILE','/uploads/clinical_photos/demo_smile_before.jpg','Ảnh nụ cười trước điều trị - Răng 21 mẻ góc cắn, xỉn màu men','2026-10-28 19:16:33'),(6,2,NULL,NULL,'BEFORE','INTRAORAL','/uploads/clinical_photos/demo_intraoral_before.jpg','Ảnh trong miệng trước can thiệp - Cận cảnh khuyết hổng men ngà răng 21','2026-10-28 19:16:33'),(7,2,NULL,NULL,'AFTER','SMILE','/uploads/clinical_photos/demo_smile_after.jpg','Ảnh nụ cười sau điều trị - Hoàn tất bọc sứ Cercon HT trắng sáng tự nhiên','2026-10-28 19:16:33'),(8,2,NULL,NULL,'AFTER','INTRAORAL','/uploads/clinical_photos/demo_intraoral_after.jpg','Ảnh trong miệng sau phục hình - Răng sứ sát khít viền nướu, chuẩn khớp cắn','2026-10-28 19:16:33'),(9,10,NULL,NULL,'BEFORE','SMILE','/uploads/clinical_photos/demo_smile_before.jpg','Ảnh nụ cười trước điều trị - Răng 21 mẻ góc cắn, xỉn màu men','2026-10-28 19:57:08'),(10,10,NULL,NULL,'BEFORE','INTRAORAL','/uploads/clinical_photos/demo_intraoral_before.jpg','Ảnh trong miệng trước can thiệp - Cận cảnh khuyết hổng men ngà răng 21','2026-10-28 19:57:08'),(11,10,NULL,NULL,'AFTER','SMILE','/uploads/clinical_photos/demo_smile_after.jpg','Ảnh nụ cười sau điều trị - Hoàn tất bọc sứ Cercon HT trắng sáng tự nhiên','2026-10-28 19:57:08'),(12,10,NULL,NULL,'AFTER','INTRAORAL','/uploads/clinical_photos/demo_intraoral_after.jpg','Ảnh trong miệng sau phục hình - Răng sứ sát khít viền nướu, chuẩn khớp cắn','2026-10-28 19:57:08'),(13,12,NULL,NULL,'BEFORE','SMILE','/uploads/clinical_photos/demo_smile_before.jpg','Ảnh nụ cười trước điều trị - Răng 21 mẻ góc cắn, xỉn màu men','2026-10-28 19:57:20'),(14,12,NULL,NULL,'BEFORE','INTRAORAL','/uploads/clinical_photos/demo_intraoral_before.jpg','Ảnh trong miệng trước can thiệp - Cận cảnh khuyết hổng men ngà răng 21','2026-10-28 19:57:20'),(15,12,NULL,NULL,'AFTER','SMILE','/uploads/clinical_photos/demo_smile_after.jpg','Ảnh nụ cười sau điều trị - Hoàn tất bọc sứ Cercon HT trắng sáng tự nhiên','2026-10-28 19:57:20'),(16,12,NULL,NULL,'AFTER','INTRAORAL','/uploads/clinical_photos/demo_intraoral_after.jpg','Ảnh trong miệng sau phục hình - Răng sứ sát khít viền nướu, chuẩn khớp cắn','2026-10-28 19:57:20'),(17,16,23,70,'BEFORE','INTRAORAL','/uploads/clinical_photos/sample-r48-before.jpg','Ảnh lâm sàng vùng răng R48 trước khi nhổ','2026-11-12 18:34:06'),(18,2,61,NULL,'BEFORE','OTHER','/uploads/nanopix/cls_1795862755101_8c9961e3.jpg','Chụp X-quang quanh chóp (Periapical)','2026-11-28 17:45:55');
/*!40000 ALTER TABLE `clinical_photos` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `clinical_workflow_sections`
--

DROP TABLE IF EXISTS `clinical_workflow_sections`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `clinical_workflow_sections` (
  `section_id` bigint NOT NULL AUTO_INCREMENT,
  `version_id` bigint NOT NULL,
  `section_code` enum('I','II','III','IV','V','VI') NOT NULL,
  `section_title` varchar(200) NOT NULL,
  `content` longtext,
  `display_order` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`section_id`),
  UNIQUE KEY `uk_cws` (`version_id`,`section_code`),
  CONSTRAINT `fk_cws_version` FOREIGN KEY (`version_id`) REFERENCES `clinical_workflow_versions` (`version_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `clinical_workflow_sections`
--

LOCK TABLES `clinical_workflow_sections` WRITE;
/*!40000 ALTER TABLE `clinical_workflow_sections` DISABLE KEYS */;
INSERT INTO `clinical_workflow_sections` VALUES (1,2,'I','Chuẩn bị vô khuẩn & Gây tê','Sát khuẩn ngoài mặt, gây tê tại chỗ vùng răng cần nhổ.',1);
/*!40000 ALTER TABLE `clinical_workflow_sections` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `clinical_workflow_step_paraclinical`
--

DROP TABLE IF EXISTS `clinical_workflow_step_paraclinical`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `clinical_workflow_step_paraclinical` (
  `step_paraclinical_id` bigint NOT NULL AUTO_INCREMENT,
  `step_id` bigint NOT NULL,
  `service_id` bigint NOT NULL,
  `is_required` tinyint(1) NOT NULL DEFAULT '1',
  `result_required` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`step_paraclinical_id`),
  UNIQUE KEY `uk_cwsp` (`step_id`,`service_id`),
  KEY `fk_cwsp_svc` (`service_id`),
  CONSTRAINT `fk_cwsp_step` FOREIGN KEY (`step_id`) REFERENCES `clinical_workflow_steps` (`step_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_cwsp_svc` FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`) ON DELETE RESTRICT
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `clinical_workflow_step_paraclinical`
--

LOCK TABLES `clinical_workflow_step_paraclinical` WRITE;
/*!40000 ALTER TABLE `clinical_workflow_step_paraclinical` DISABLE KEYS */;
INSERT INTO `clinical_workflow_step_paraclinical` VALUES (1,4,16,1,1);
/*!40000 ALTER TABLE `clinical_workflow_step_paraclinical` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `clinical_workflow_step_roles`
--

DROP TABLE IF EXISTS `clinical_workflow_step_roles`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `clinical_workflow_step_roles` (
  `step_role_id` bigint NOT NULL AUTO_INCREMENT,
  `step_id` bigint NOT NULL,
  `role_id` bigint NOT NULL,
  `is_primary` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`step_role_id`),
  UNIQUE KEY `uk_cwsr` (`step_id`,`role_id`),
  KEY `fk_cwsr_role` (`role_id`),
  CONSTRAINT `fk_cwsr_role` FOREIGN KEY (`role_id`) REFERENCES `roles` (`role_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_cwsr_step` FOREIGN KEY (`step_id`) REFERENCES `clinical_workflow_steps` (`step_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `clinical_workflow_step_roles`
--

LOCK TABLES `clinical_workflow_step_roles` WRITE;
/*!40000 ALTER TABLE `clinical_workflow_step_roles` DISABLE KEYS */;
INSERT INTO `clinical_workflow_step_roles` VALUES (1,5,2,1),(2,4,2,1);
/*!40000 ALTER TABLE `clinical_workflow_step_roles` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `clinical_workflow_steps`
--

DROP TABLE IF EXISTS `clinical_workflow_steps`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `clinical_workflow_steps` (
  `step_id` bigint NOT NULL AUTO_INCREMENT,
  `version_id` bigint NOT NULL,
  `parent_step_id` bigint DEFAULT NULL,
  `step_code` varchar(30) NOT NULL,
  `step_name` varchar(200) NOT NULL,
  `step_description` text,
  `step_type` enum('CLINICAL','DECISION','FOLLOW_UP','PARACLINICAL','TREATMENT') NOT NULL,
  `sequence_order` int NOT NULL,
  `is_optional` tinyint(1) NOT NULL DEFAULT '0',
  `completion_criteria` text,
  `requires_clinical_approval` tinyint(1) NOT NULL DEFAULT '0',
  `estimated_duration_minutes` int DEFAULT NULL,
  `target_queue_type` enum('EXAM','PARACLINICAL','PAYMENT','RECEPTION','RESULT_READING','TREATMENT') DEFAULT NULL,
  `queue_priority` int NOT NULL DEFAULT '0',
  `status` enum('ACTIVE','INACTIVE') NOT NULL,
  `step_price` decimal(15,2) DEFAULT NULL,
  `adhoc_execution_id` bigint DEFAULT NULL,
  `custom_fields_json` text,
  `frame_key` varchar(40) DEFAULT NULL,
  PRIMARY KEY (`step_id`),
  UNIQUE KEY `uk_cwst_code` (`version_id`,`step_code`),
  KEY `fk_cwst_parent` (`parent_step_id`),
  CONSTRAINT `fk_cwst_parent` FOREIGN KEY (`parent_step_id`) REFERENCES `clinical_workflow_steps` (`step_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_cwst_ver` FOREIGN KEY (`version_id`) REFERENCES `clinical_workflow_versions` (`version_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=330 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `clinical_workflow_steps`
--

LOCK TABLES `clinical_workflow_steps` WRITE;
/*!40000 ALTER TABLE `clinical_workflow_steps` DISABLE KEYS */;
INSERT INTO `clinical_workflow_steps` VALUES (4,2,NULL,'STEP_1','Chụp X-quang & Đánh giá chân răng','Kiểm tra hình thể chân răng và ống thần kinh','PARACLINICAL',1,0,NULL,0,15,NULL,0,'ACTIVE',NULL,NULL,NULL,NULL),(5,2,NULL,'STEP_2','Tiểu phẫu nhổ răng & Khâu vạt','Thực hiện nhổ bằng sóng siêu âm Piezotome','CLINICAL',2,0,NULL,0,15,NULL,0,'ACTIVE',NULL,NULL,NULL,NULL),(7,3,NULL,'PH-B1','Khám lâm sàng cùi răng','Kiểm tra cùi răng, đường hoàn tất, mô nướu xung quanh và độ nhạy cảm trước gắn mão.','CLINICAL',1,0,'Cùi răng hoàn thiện bờ vai rõ, mô nướu hồng hào ổn định',0,15,NULL,0,'ACTIVE',500000.00,NULL,NULL,'CLINICAL_EXAM'),(8,3,NULL,'PH-B2','X-quang kiểm tra mô quanh chóp','Kiểm tra phim X-quang vùng chóp và chất lượng nội nha trước khi thử và gắn mão sứ cố định.','PARACLINICAL',2,0,'Có phim X-quang quanh chóp đạt chuẩn không thấu quang bệnh lý',0,15,NULL,0,'ACTIVE',500000.00,NULL,NULL,'XRAY'),(9,3,NULL,'PH-B3','Thử mão','Nhận mẫu từ xưởng Labo, thử mão trên miệng bệnh nhân và đánh giá độ khít sát bờ viền, khớp cắn.','TREATMENT',3,0,'Đánh giá độ khít đạt chuẩn và xác nhận màu sắc với bệnh nhân',0,25,NULL,0,'ACTIVE',2000000.00,NULL,'[{\"id\":\"cf-do-khit\",\"label\":\"Độ khít\",\"type\":\"select\",\"options\":[\"Đạt\",\"Cần chỉnh\"]}]','PROSTHETICS_LABO'),(10,3,NULL,'PH-B4','Gắn cố định & Dặn dò','Gắn cố định mão toàn sứ Zirconia bằng xi măng chuyên dụng, làm sạch xi măng dư và dặn dò vệ sinh.','TREATMENT',4,0,'Mão sứ khít sát, không cộm khớp cắn, sạch xi măng dư dưới nướu',0,20,NULL,0,'ACTIVE',1500000.00,NULL,NULL,'PROCEDURE'),(11,4,NULL,'XN-B1','Lấy mẫu & ghi nhận chỉ số tiền thủ thuật','Lấy mẫu máu xét nghiệm công thức máu, thời gian đông chảy máu trước can thiệp.','CLINICAL',1,0,'Các chỉ số đông máu và sinh hóa đạt ngưỡng an toàn thủ thuật',0,15,NULL,0,'ACTIVE',350000.00,NULL,NULL,'PROCEDURE'),(14,6,NULL,'B1','Khám khớp cắn & lấy dấu mẫu hàm','Khám khoang miệng, giải thích cho bệnh nhân rõ ràng quy trình kỹ thuật','CLINICAL',1,0,'Bệnh nhân nắm rõ chỉ định và đồng thuận',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(15,6,NULL,'B2','Đọc phim chỉnh nha','Thao tác chuẩn xác theo quy trình chuyên môn Bộ Y Tế','PARACLINICAL',2,0,'Đảm bảo vô trùng tuyệt đối và đạt chuẩn kỹ thuật',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(16,6,NULL,'B3','Gắn khí cụ / mắc cài','Kiểm tra kết quả lâm sàng, sát khuẩn vùng can thiệp và dặn dò chăm sóc','CLINICAL',3,0,'Vùng điều trị sạch sẽ, bệnh nhân ổn định',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(17,7,NULL,'B1','Khám lâm sàng vùng răng chỉ định','Khám khoang miệng, giải thích cho bệnh nhân rõ ràng quy trình kỹ thuật','CLINICAL',1,0,'Bệnh nhân nắm rõ chỉ định và đồng thuận',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(18,7,NULL,'B2','Khám lâm sàng vùng răng chỉ định','Thao tác chuẩn xác theo quy trình chuyên môn Bộ Y Tế','PARACLINICAL',2,0,'Đảm bảo vô trùng tuyệt đối và đạt chuẩn kỹ thuật',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(19,7,NULL,'B3','Thực hiện nhổ răng','Kiểm tra kết quả lâm sàng, sát khuẩn vùng can thiệp và dặn dò chăm sóc','FOLLOW_UP',3,0,'Vùng điều trị sạch sẽ, bệnh nhân ổn định',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(20,3,NULL,'ADHOC-2-62407','găn rang',NULL,'TREATMENT',5,0,NULL,0,15,NULL,0,'ACTIVE',0.00,2,NULL,'PROSTHETICS_LABO'),(21,8,NULL,'B1','Khám khớp cắn & lấy dấu mẫu hàm','Khám khoang miệng, giải thích cho bệnh nhân rõ ràng quy trình kỹ thuật','CLINICAL',1,0,'Bệnh nhân nắm rõ chỉ định và đồng thuận',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(22,8,NULL,'B4','lấy máu','','PARACLINICAL',2,0,'',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(23,8,NULL,'B2','Đọc phim chỉnh nha','Thao tác chuẩn xác theo quy trình chuyên môn Bộ Y Tế','PARACLINICAL',3,0,'Đảm bảo vô trùng tuyệt đối và đạt chuẩn kỹ thuật',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(24,8,NULL,'B3','Gắn khí cụ / mắc cài','Kiểm tra kết quả lâm sàng, sát khuẩn vùng can thiệp và dặn dò chăm sóc','CLINICAL',4,0,'Vùng điều trị sạch sẽ, bệnh nhân ổn định',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(25,9,NULL,'PH-B1','Khám lâm sàng cùi răng','Kiểm tra cùi răng, đường hoàn tất, mô nướu xung quanh và độ nhạy cảm trước gắn mão.','CLINICAL',1,0,'Cùi răng hoàn thiện bờ vai rõ, mô nướu hồng hào ổn định',0,15,NULL,0,'ACTIVE',500000.00,NULL,NULL,'CLINICAL_EXAM'),(26,9,NULL,'PH-B2','X-quang kiểm tra mô quanh chóp','Kiểm tra phim X-quang vùng chóp và chất lượng nội nha trước khi thử và gắn mão sứ cố định.','PARACLINICAL',2,0,'Có phim X-quang quanh chóp đạt chuẩn không thấu quang bệnh lý',0,15,NULL,0,'ACTIVE',500000.00,NULL,NULL,'XRAY'),(27,9,NULL,'PH-B3','Thử mão','Nhận mẫu từ xưởng Labo, thử mão trên miệng bệnh nhân và đánh giá độ khít sát bờ viền, khớp cắn.','TREATMENT',3,0,'Đánh giá độ khít đạt chuẩn và xác nhận màu sắc với bệnh nhân',0,25,NULL,0,'ACTIVE',2000000.00,NULL,'[{\"id\":\"cf-do-khit\",\"label\":\"Độ khít\",\"type\":\"select\",\"options\":[\"yes\",\"no\",\"abc\"],\"placeholder\":\"\"}]','PROSTHETICS_LABO'),(28,9,NULL,'PH-B4','Gắn cố định & Dặn dò','Gắn cố định mão toàn sứ Zirconia bằng xi măng chuyên dụng, làm sạch xi măng dư và dặn dò vệ sinh.','TREATMENT',4,0,'Mão sứ khít sát, không cộm khớp cắn, sạch xi măng dư dưới nướu',0,20,NULL,0,'ACTIVE',1500000.00,NULL,NULL,'PROCEDURE'),(29,10,NULL,'PH-B1','Khám lâm sàng cùi răng','Kiểm tra cùi răng, đường hoàn tất, mô nướu xung quanh và độ nhạy cảm trước gắn mão.','CLINICAL',1,0,'Cùi răng hoàn thiện bờ vai rõ, mô nướu hồng hào ổn định',0,15,NULL,0,'ACTIVE',500000.00,NULL,NULL,'CLINICAL_EXAM'),(30,10,NULL,'PH-B2','X-quang kiểm tra mô quanh chóp','Kiểm tra phim X-quang vùng chóp và chất lượng nội nha trước khi thử và gắn mão sứ cố định.','PARACLINICAL',2,0,'Có phim X-quang quanh chóp đạt chuẩn không thấu quang bệnh lý',0,15,NULL,0,'ACTIVE',500000.00,NULL,NULL,'XRAY'),(31,10,NULL,'PH-B3','Thử mão','Nhận mẫu từ xưởng Labo, thử mão trên miệng bệnh nhân và đánh giá độ khít sát bờ viền, khớp cắn.','TREATMENT',3,0,'Đánh giá độ khít đạt chuẩn và xác nhận màu sắc với bệnh nhân',0,25,NULL,0,'ACTIVE',2000000.00,NULL,'[{\"id\":\"cf-do-khit\",\"label\":\"Độ khít\",\"type\":\"select\",\"options\":[\"yes\",\"no\",\"abc\"],\"placeholder\":\"\"}]','PROSTHETICS_LABO'),(32,10,NULL,'PH-B4','Gắn cố định & Dặn dò','Gắn cố định mão toàn sứ Zirconia bằng xi măng chuyên dụng, làm sạch xi măng dư và dặn dò vệ sinh.','TREATMENT',4,0,'Mão sứ khít sát, không cộm khớp cắn, sạch xi măng dư dưới nướu',0,20,NULL,0,'ACTIVE',1500000.00,NULL,NULL,'PROCEDURE'),(33,11,NULL,'B1','Khám lâm sàng vùng răng chỉ định','Khám khoang miệng, giải thích cho bệnh nhân rõ ràng quy trình kỹ thuật','CLINICAL',1,0,'Bệnh nhân nắm rõ chỉ định và đồng thuận',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(34,11,NULL,'B2','Khám lâm sàng vùng răng chỉ định','Thao tác chuẩn xác theo quy trình chuyên môn Bộ Y Tế','PARACLINICAL',2,0,'Đảm bảo vô trùng tuyệt đối và đạt chuẩn kỹ thuật',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(35,11,NULL,'B3','Thực hiện nhổ răng','Kiểm tra kết quả lâm sàng, sát khuẩn vùng can thiệp và dặn dò chăm sóc','FOLLOW_UP',3,0,'Vùng điều trị sạch sẽ, bệnh nhân ổn định',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(36,12,NULL,'PH-B1','Khám lâm sàng cùi răng','Kiểm tra cùi răng, đường hoàn tất, mô nướu xung quanh và độ nhạy cảm trước gắn mão.','CLINICAL',1,0,'Cùi răng hoàn thiện bờ vai rõ, mô nướu hồng hào ổn định',0,15,NULL,0,'ACTIVE',500000.00,NULL,NULL,'CLINICAL_EXAM'),(37,12,NULL,'PH-B2','X-quang kiểm tra mô quanh chóp','Kiểm tra phim X-quang vùng chóp và chất lượng nội nha trước khi thử và gắn mão sứ cố định.','PARACLINICAL',2,0,'Có phim X-quang quanh chóp đạt chuẩn không thấu quang bệnh lý',0,15,NULL,0,'ACTIVE',500000.00,NULL,NULL,'XRAY'),(38,12,NULL,'PH-B3','Thử mão','Nhận mẫu từ xưởng Labo, thử mão trên miệng bệnh nhân và đánh giá độ khít sát bờ viền, khớp cắn.','TREATMENT',3,0,'Đánh giá độ khít đạt chuẩn và xác nhận màu sắc với bệnh nhân',0,25,NULL,0,'ACTIVE',2000000.00,NULL,'[{\"id\":\"cf-do-khit\",\"label\":\"Độ khít\",\"type\":\"select\",\"options\":[\"Đạt\",\"Cần chỉnh\"],\"placeholder\":\"\"}]','PROSTHETICS_LABO'),(39,12,NULL,'PH-B4','Gắn cố định & Dặn dò','Gắn cố định mão toàn sứ Zirconia bằng xi măng chuyên dụng, làm sạch xi măng dư và dặn dò vệ sinh.','TREATMENT',4,0,'Mão sứ khít sát, không cộm khớp cắn, sạch xi măng dư dưới nướu',0,20,NULL,0,'ACTIVE',1500000.00,NULL,NULL,'PROCEDURE'),(40,13,NULL,'B1','Khám lâm sàng vùng răng chỉ định','Khám khoang miệng, giải thích cho bệnh nhân rõ ràng quy trình kỹ thuật','CLINICAL',1,0,'Bệnh nhân nắm rõ chỉ định và đồng thuận',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(41,13,NULL,'B2','Khám lâm sàng vùng răng chỉ định','Thao tác chuẩn xác theo quy trình chuyên môn Bộ Y Tế','PARACLINICAL',2,0,'Đảm bảo vô trùng tuyệt đối và đạt chuẩn kỹ thuật',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(42,13,NULL,'B3','Thực hiện nhổ răng','Kiểm tra kết quả lâm sàng, sát khuẩn vùng can thiệp và dặn dò chăm sóc','FOLLOW_UP',3,0,'Vùng điều trị sạch sẽ, bệnh nhân ổn định',0,40,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(43,14,NULL,'B1','Khám khớp cắn & lấy dấu mẫu hàm','Khám khoang miệng, giải thích cho bệnh nhân rõ ràng quy trình kỹ thuật','CLINICAL',1,0,'Bệnh nhân nắm rõ chỉ định và đồng thuận',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(44,14,NULL,'B2','Đọc phim chỉnh nha','Thao tác chuẩn xác theo quy trình chuyên môn Bộ Y Tế','PARACLINICAL',2,0,'Đảm bảo vô trùng tuyệt đối và đạt chuẩn kỹ thuật',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(45,14,NULL,'B3','Gắn khí cụ / mắc cài','Kiểm tra kết quả lâm sàng, sát khuẩn vùng can thiệp và dặn dò chăm sóc','CLINICAL',3,0,'Vùng điều trị sạch sẽ, bệnh nhân ổn định',0,40,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(46,15,NULL,'PH-B1','Khám lâm sàng cùi răng','Kiểm tra cùi răng, đường hoàn tất, mô nướu xung quanh và độ nhạy cảm trước gắn mão.','CLINICAL',1,0,'Cùi răng hoàn thiện bờ vai rõ, mô nướu hồng hào ổn định',0,15,NULL,0,'ACTIVE',500000.00,NULL,NULL,'CLINICAL_EXAM'),(47,15,NULL,'PH-B2','X-quang kiểm tra mô quanh chóp','Kiểm tra phim X-quang vùng chóp và chất lượng nội nha trước khi thử và gắn mão sứ cố định.','PARACLINICAL',2,0,'Có phim X-quang quanh chóp đạt chuẩn không thấu quang bệnh lý',0,15,NULL,0,'ACTIVE',500000.00,NULL,NULL,'XRAY'),(48,15,NULL,'PH-B3','Thử mão','Nhận mẫu từ xưởng Labo, thử mão trên miệng bệnh nhân và đánh giá độ khít sát bờ viền, khớp cắn.','TREATMENT',3,0,'Đánh giá độ khít đạt chuẩn và xác nhận màu sắc với bệnh nhân',0,25,NULL,0,'ACTIVE',2000000.00,NULL,'[{\"id\":\"cf-do-khit\",\"label\":\"Độ khít\",\"type\":\"select\",\"options\":[\"Đạt\",\"Cần chỉnh\",\"làm lại\"],\"placeholder\":\"\"}]','PROSTHETICS_LABO'),(49,15,NULL,'PH-B4','Gắn cố định & Dặn dò','Gắn cố định mão toàn sứ Zirconia bằng xi măng chuyên dụng, làm sạch xi măng dư và dặn dò vệ sinh.','TREATMENT',4,0,'Mão sứ khít sát, không cộm khớp cắn, sạch xi măng dư dưới nướu',0,20,NULL,0,'ACTIVE',1500000.00,NULL,NULL,'PROCEDURE'),(50,16,NULL,'PH-B1','Khám lâm sàng cùi răng','Kiểm tra cùi răng, đường hoàn tất, mô nướu xung quanh và độ nhạy cảm trước gắn mão.','CLINICAL',1,0,'Cùi răng hoàn thiện bờ vai rõ, mô nướu hồng hào ổn định',0,15,NULL,0,'ACTIVE',500000.00,NULL,NULL,'CLINICAL_EXAM'),(51,16,NULL,'PH-B2','X-quang kiểm tra mô quanh chóp','Kiểm tra phim X-quang vùng chóp và chất lượng nội nha trước khi thử và gắn mão sứ cố định.','PARACLINICAL',2,0,'Có phim X-quang quanh chóp đạt chuẩn không thấu quang bệnh lý',0,15,NULL,0,'ACTIVE',500000.00,NULL,NULL,'XRAY'),(52,16,NULL,'PH-B3','Thử mão','Nhận mẫu từ xưởng Labo, thử mão trên miệng bệnh nhân và đánh giá độ khít sát bờ viền, khớp cắn.','TREATMENT',3,0,'Đánh giá độ khít đạt chuẩn và xác nhận màu sắc với bệnh nhân',0,25,NULL,0,'ACTIVE',2000000.00,NULL,'[{\"id\":\"cf-do-khit\",\"label\":\"Độ khít\",\"type\":\"select\",\"options\":[\"Đạt\",\"Cần chỉnh\"],\"placeholder\":\"\"}]','PROSTHETICS_LABO'),(53,16,NULL,'PH-B4','Gắn cố định & Dặn dò','Gắn cố định mão toàn sứ Zirconia bằng xi măng chuyên dụng, làm sạch xi măng dư và dặn dò vệ sinh.','TREATMENT',4,0,'Mão sứ khít sát, không cộm khớp cắn, sạch xi măng dư dưới nướu',0,20,NULL,0,'ACTIVE',1500000.00,NULL,NULL,'PROCEDURE'),(54,17,NULL,'B1','Khám lâm sàng và giải thích','Khám khoang miệng, giải thích cho bệnh nhân rõ ràng quy trình kỹ thuật','CLINICAL',1,0,'Bệnh nhân nắm rõ chỉ định và đồng thuận',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(55,17,NULL,'B2','x-quang','Thao tác chuẩn xác theo quy trình chuyên môn Bộ Y Tế','PARACLINICAL',2,0,'Đảm bảo vô trùng tuyệt đối và đạt chuẩn kỹ thuật',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(56,17,NULL,'B3','nhổ răng','Kiểm tra kết quả lâm sàng, sát khuẩn vùng can thiệp và dặn dò chăm sóc','FOLLOW_UP',3,0,'Vùng điều trị sạch sẽ, bệnh nhân ổn định',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(57,18,NULL,'B1','Khám lâm sàng và giải thích','Khám khoang miệng, giải thích cho bệnh nhân rõ ràng quy trình kỹ thuật','CLINICAL',1,0,'Bệnh nhân nắm rõ chỉ định và đồng thuận',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(58,18,NULL,'B2','x-quang','Thao tác chuẩn xác theo quy trình chuyên môn Bộ Y Tế','PARACLINICAL',2,0,'ảnh rõ nét',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(59,18,NULL,'B3','nhổ răng','Kiểm tra kết quả lâm sàng, sát khuẩn vùng can thiệp và dặn dò chăm sóc','FOLLOW_UP',3,0,'Vùng điều trị sạch sẽ, bệnh nhân ổn định',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(60,19,NULL,'B1','Khám lâm sàng và giải thích','Khám khoang miệng, giải thích cho bệnh nhân rõ ràng quy trình kỹ thuật','CLINICAL',1,0,'Bệnh nhân nắm rõ chỉ định và đồng thuận',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(61,19,NULL,'B2','x-quang','Thao tác chuẩn xác theo quy trình chuyên môn Bộ Y Tế','PARACLINICAL',2,0,'Đảm bảo vô trùng tuyệt đối và đạt chuẩn kỹ thuật',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(62,19,NULL,'B3','nhổ răng','Kiểm tra kết quả lâm sàng, sát khuẩn vùng can thiệp và dặn dò chăm sóc','FOLLOW_UP',3,0,'Vùng điều trị sạch sẽ, bệnh nhân ổn định',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(63,20,NULL,'B1','Tiếp nhận chỉ định & chuẩn bị bảo hộ tia X','Đối chiếu thông tin bệnh nhân, vị trí răng cần chụp; tháo vật kim loại vùng mặt và mặc áo chì, vòng cổ chì bảo hộ.','CLINICAL',1,0,'Đúng bệnh nhân, đúng răng chỉ định, đảm bảo an toàn bức xạ.',0,3,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(64,20,NULL,'B2','Đặt cảm biến/phim quanh chóp & phát tia X','Bọc túi vô khuẩn cho cảm biến kỹ thuật số (Sensor), đặt đúng góc phân giác hoặc song song với trục răng cần khảo sát và tiến hành phát tia.','PARACLINICAL',2,0,'Hình ảnh phim rõ nét thấy đủ thân răng, chân răng và vùng xương quanh chóp ≥ 2mm.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(65,20,NULL,'B3','Kiểm tra chất lượng ảnh & trả kết quả đọc phim','Lưu ảnh vào hồ sơ bệnh án điện tử, đối chiếu tổn thương quanh chóp/sâu răng/ống tủy và bàn giao kết quả cho bác sĩ điều trị.','FOLLOW_UP',3,0,'Ảnh phim đạt chuẩn chẩn đoán và đã cập nhật trên hệ thống.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(66,21,NULL,'B1','Tiếp nhận chỉ định & chuẩn bị an toàn bức xạ','Kiểm tra chỉ định, hỏi tiền sử mang thai (với bệnh nhân nữ), tháo trang sức/kính/hàm tháo lắp kim loại và mặc áo chì bảo hộ.','CLINICAL',1,0,'Bệnh nhân không mang vật cản quang, đảm bảo an toàn tia X.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(67,21,NULL,'B2','Định vị tư thế đầu & chụp phim Panorama toàn hàm','Hướng dẫn bệnh nhân cắn rãnh định vị răng cửa, căn chỉnh tia laser mặt phẳng dọc giữa & Frankfurt, giữ yên đầu khi máy quay 180 độ.','PARACLINICAL',2,0,'Phim cân đối 2 bên, hiển thị rõ toàn bộ 2 cung hàm, lồi cầu và xoang hàm.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(68,21,NULL,'B3','Kiểm tra ảnh kỹ thuật số & trả kết quả khảo sát','Đánh giá độ tương phản, lưu phim kỹ thuật số lên hồ sơ khám và ghi nhận kết luận khảo sát ban đầu.','FOLLOW_UP',3,0,'Phim toàn cảnh rõ nét không nhòe chuyển động, đã gắn vào lượt khám.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(69,22,NULL,'B1','Tiếp nhận chỉ định vùng FOV & chuẩn bị bảo hộ','Xác định vùng khảo sát (FOV 1 hàm, 2 hàm hay khu trú), tháo toàn bộ vật kim loại vùng đầu cổ và mặc áo chì bảo hộ.','CLINICAL',1,0,'Đúng vùng FOV chỉ định và đảm bảo quy chuẩn an toàn bức xạ.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(70,22,NULL,'B2','Định vị bệnh nhân & quét cắt lớp CT ConeBeam 3D','Cố định cằm và thái dương trên máy CBCT, kiểm tra ảnh định vị (Scout view), hướng dẫn bệnh nhân giữ bất động hoàn toàn trong suốt chu kỳ quét 3D.','PARACLINICAL',2,0,'Dữ liệu DICOM 3D thu nhận đầy đủ, không nhiễu cử động (motion artifact).',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(71,22,NULL,'B3','Dựng hình 3D, đo đạc thông số & trả kết quả','Dựng các lát cắt Axial/Coronal/Sagittal, đo chiều cao/chiều rộng xương, khoảng cách ống thần kinh/đáy xoang và gửi kết quả cho bác sĩ.','FOLLOW_UP',3,0,'Hoàn tất dựng hình 3D và lưu kết luận khảo sát xương hàm lên hệ thống.',1,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(72,23,NULL,'B1','Đối chiếu chỉ định & khai thác tiền sử dùng thuốc','Xác nhận thông tin bệnh nhân, khai thác tiền sử rối loạn đông máu và các thuốc chống đông/chống kết tập tiểu cầu đang sử dụng.','CLINICAL',1,0,'Ghi nhận đầy đủ tiền sử đông máu và xác nhận đúng ống nghiệm Citrate.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(73,23,NULL,'B2','Lấy mẫu máu tĩnh mạch vô khuẩn & bảo quản mẫu','Sát khuẩn vị trí chọc tĩnh mạch, lấy đủ thể tích máu vào ống chống đông Natri Citrate 3.2%, đảo nhẹ ống đúng kỹ thuật, băng ép cầm máu vị trí lấy.','PARACLINICAL',2,0,'Mẫu máu đạt tỷ lệ chuẩn không đông cục/tán huyết, bệnh nhân cầm máu tốt.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(74,23,NULL,'B3','Cập nhật chỉ số PT/APTT/INR & bác sĩ đánh giá tiền phẫu','Nhập kết quả xét nghiệm PT, APTT, INR vào hồ sơ; bác sĩ đánh giá mức độ an toàn trước khi tiến hành thủ thuật xâm lấn.','DECISION',3,0,'Có đầy đủ chỉ số PT/APTT/INR và xác nhận đủ điều kiện tiểu phẫu.',1,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(75,24,NULL,'B1','Tiếp nhận chỉ định & chuẩn bị chụp đo sọ','Đối chiếu thông tin bệnh nhân, tháo khuyên tai/kính mắt/vật cản quang vùng đầu mặt và mặc áo chì bảo hộ.','CLINICAL',1,0,'Đảm bảo không còn vật cản quang che khuất mốc giải phẫu sọ mặt.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(76,24,NULL,'B2','Định vị khung giữ tai (Cephalostat) & phát tia','Định vị 2 nút tai đối xứng, chỉnh thanh tựa mũi (Nasion), hướng dẫn bệnh nhân cắn khít khớp trung tâm, môi thả lỏng và phát tia.','PARACLINICAL',2,0,'Phim sọ nghiêng thấy rõ các mốc Sella, Nasion, điểm A, điểm B và mô mềm mặt nghiêng.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(77,24,NULL,'B3','Kiểm tra độ nét & chuyển hồ sơ phân tích chỉnh nha','Kiểm tra chồng ảnh bờ dưới xương hàm, lưu phim kỹ thuật số lên hồ sơ để bác sĩ thực hiện đo vẽ phân tích Cephalometric.','FOLLOW_UP',3,0,'Phim đạt tiêu chuẩn đo vẽ chỉnh nha và đã lưu trên hệ thống.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(78,25,NULL,'B1','Thăm khám mức độ vôi răng & tình trạng viêm nướu','Khám khoang miệng, đánh giá mức độ vôi răng trên lợi/dưới lợi, chảy máu nướu và giải thích quy trình cho bệnh nhân.','CLINICAL',1,0,'Đánh giá rõ phân độ cao răng và tình trạng mô nướu.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(79,25,NULL,'B2','Lấy vôi răng siêu âm trên và dưới nướu','Sử dụng đầu rung máy siêu âm ở góc 15–20 độ kết hợp tia nước làm mát vô khuẩn, làm sạch hoàn toàn vôi răng các mặt răng và khe nướu.','TREATMENT',2,0,'Sạch hoàn toàn vôi răng 2 hàm, không gây tổn thương men răng và mô nướu lành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(80,25,NULL,'B3','Đánh bóng mặt răng & bơm rửa sát khuẩn','Đánh bóng bề mặt men răng bằng chổi cước/đài cao su và bột đánh bóng mịn; súc rửa sát khuẩn, kiểm tra cầm máu và dặn dò vệ sinh răng miệng.','FOLLOW_UP',3,0,'Bề mặt răng nhẵn bóng, nướu cầm máu tốt, hẹn tái khám định kỳ 6 tháng.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(81,26,NULL,'B1','Khai thác lý do khám, tiền sử y khoa & sinh hiệu','Hỏi lý do đến khám, triệu chứng đau/ê buốt, tiền sử bệnh toàn thân (tim mạch, tiểu đường, huyết áp), dị ứng thuốc và kiểm tra sinh hiệu.','CLINICAL',1,0,'Ghi nhận đầy đủ bệnh sử, tiền sử dị ứng và sinh hiệu ban đầu.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(82,26,NULL,'B2','Khám ngoài mặt, trong miệng & lập sơ đồ răng FDI','Khám khớp thái dương hàm, niêm mạc miệng, nha chu, cao răng và kiểm tra từng răng trên sơ đồ FDI phát hiện sâu răng, mòn cổ, mất răng.','CLINICAL',2,0,'Cập nhật đầy đủ tình trạng răng miệng và chẩn đoán sơ bộ trên sơ đồ FDI.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(83,26,NULL,'B3','Chỉ định chụp phim bổ trợ (nếu cần)','Đề xuất chụp X-quang quanh chóp hoặc Panorama khi nghi ngờ tổn thương tủy, quanh chóp hoặc răng ngầm.','PARACLINICAL',3,1,'Có kết quả phim hoặc xác nhận không cần cận lâm sàng.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(84,26,NULL,'B4','Kết luận chẩn đoán & tư vấn kế hoạch điều trị','Giải thích tình trạng răng miệng hiện tại, trình bày các phương án điều trị, chi phí dự kiến, thời gian và hướng dẫn dự phòng.','DECISION',4,0,'Bệnh nhân nắm rõ tình trạng răng miệng và định hướng điều trị tiếp theo.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(85,27,NULL,'B1','Thăm khám khoang miệng & đánh giá cao răng','Kiểm tra mức độ cao răng trên lợi, dưới lợi, độ sâu túi nha chu và mức độ viêm nướu; cho bệnh nhân súc miệng sát khuẩn trước thủ thuật.','CLINICAL',1,0,'Xác định rõ phân độ cao răng (độ 1–3) và tình trạng nha chu.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(86,27,NULL,'B2','Lấy cao răng siêu âm trên và dưới lợi 2 hàm','Dùng máy siêu âm Cavitron với đầu tip vô khuẩn nghiêng 15–20 độ di chuyển liên tục dưới tia nước mát, lấy sạch vôi răng và mảng bám kẽ răng.','TREATMENT',2,0,'Loại bỏ sạch toàn bộ mảng bám và vôi răng trên & dưới nướu.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(87,27,NULL,'B3','Đánh bóng bề mặt men răng bằng bột Prophy','Dùng đài cao su/chổi cước kết hợp bột đánh bóng nha khoa mịn đánh nhẵn các mặt ngoài, mặt trong và kẽ răng nhằm hạn chế tái bám mảng bám.','TREATMENT',3,0,'Bề mặt men răng sáng bóng, láng mịn, sạch vết ố màu ngoại lai.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(88,27,NULL,'B4','Bơm rửa sát khuẩn khe nướu & dặn dò chăm sóc','Bơm rửa khe nướu bằng dung dịch sát khuẩn (Chlorhexidine 0.12% / nước muối sinh lý), kiểm tra cầm máu và hướng dẫn chải răng, dùng chỉ nha khoa.','FOLLOW_UP',4,0,'Nướu cầm máu tốt, bệnh nhân nắm vững hướng dẫn vệ sinh & tái khám 6 tháng.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(89,28,NULL,'B1','Tiếp nhận chỉ định & mặc áo chì bảo hộ','Xác định chính xác số răng FDI cần khảo sát, giải thích ngắn gọn cho bệnh nhân và mặc áo chì bảo vệ tuyến giáp.','CLINICAL',1,0,'Đúng răng chỉ định, tuân thủ an toàn bức xạ.',0,3,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(90,28,NULL,'B2','Chụp phim bằng cảm biến kỹ thuật số (Sensor)','Đặt cảm biến bọc vỏ vô trùng đúng vị trí chóp răng, chỉnh côn chụp đúng góc độ và thực hiện phát tia liều thấp.','PARACLINICAL',2,0,'Thu được ảnh kỹ thuật số sắc nét, không cắt chóp hay biến dạng tỷ lệ.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(91,28,NULL,'B3','Đọc sơ bộ & đính kèm ảnh phim vào lượt khám','Tối ưu tương phản ảnh trên phần mềm, lưu vào bệnh án và thông báo bác sĩ đọc kết quả chẩn đoán.','FOLLOW_UP',3,0,'Ảnh phim quanh chóp đã lưu đầy đủ vào hồ sơ bệnh nhân.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(92,29,NULL,'B1','Khám xoang sâu, thử tủy & so màu Composite','Đánh giá độ sâu xoang sâu (phân loại Black I–V), kiểm tra tình trạng tủy sống và so màu răng theo bảng màu VITA.','CLINICAL',1,0,'Xác định đúng chỉ định hàn răng và chọn đúng tone màu Composite hài hòa.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(93,29,NULL,'B2','Sửa soạn xoang hàn & cách ly khô ráo','Nạo sạch hoàn toàn tổ chức ngà sâu mủn, tạo hình bờ xoang vát men 45 độ, làm sạch xoang và cách ly bằng bông cuộn hoặc đê cao su (Rubber dam).','TREATMENT',2,0,'Xoang sạch hoàn toàn mô sâu, đáy xoang vững chắc, vùng thao tác khô tuyệt đối.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(94,29,NULL,'B3','Xử lý bề mặt men ngà (Etching & Bonding)','Đặt gel Acid Phosphoric 37% lên men 15–20 giây và ngà 10 giây, rửa sạch thổi khô vừa ẩm, quét keo dán Bonding và chiếu đèn LED quang trùng hợp 20 giây.','TREATMENT',3,0,'Lớp Bonding phủ đều bóng, quang trùng hợp cứng chắc đạt độ bám dính chuẩn.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(95,29,NULL,'B4','Đắp Composite từng lớp & tái tạo hình thể giải phẫu','Đặt Composite từng lớp nghiêng dày ≤ 2mm, chiếu đèn 20–40 giây mỗi lớp; điêu khắc tái tạo múi rãnh và điểm tiếp xúc bên tự nhiên.','TREATMENT',4,0,'Miếng trám kín khít bờ, hình thể giải phẫu múi rãnh và tiếp xúc bên chuẩn.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(96,29,NULL,'B5','Kiểm tra khớp cắn & đánh bóng hoàn thiện','Thử giấy cắn mài chỉnh điểm chạm sớm ở cắn trung tâm và vận động sang bên; đánh bóng láng mịn bằng đĩa Sof-Lex và mũi đánh bóng.','FOLLOW_UP',5,0,'Không cộm vướng khớp cắn, ranh giới miếng hàn trơn láng không khấc bờ.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(97,30,NULL,'B1','Khám lâm sàng, chụp X-quang chẩn đoán & gây tê','Đánh giá triệu chứng đau, gõ dọc/ngang, thử tủy; chụp X-quang quanh chóp khảo sát hệ thống ống tủy răng hàm và tiến hành gây tê vô cảm.','CLINICAL',1,0,'Có phim chẩn đoán rõ chóp chân răng và vô cảm hoàn toàn vùng điều trị.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(98,30,NULL,'B2','Cách ly răng, mở tủy & thăm dò các lỗ ống tủy','Đặt đê cao su cách ly, mở đường vào buồng tủy thẳng trục, loại bỏ toàn bộ trần buồng tủy và tìm đủ 3–4 lỗ ống tủy răng hàm (bao gồm MB2 nếu có).','TREATMENT',2,0,'Bộc lộ rõ sàn buồng tủy và toàn bộ lỗ ống tủy, không thủng sàn/thành.',1,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'ENDODONTICS'),(99,30,NULL,'B3','Đo chiều dài làm việc & tạo hình hệ thống ống tủy','Dùng file tay #10/#15 kết hợp máy định vị chóp (Apex Locator) xác định chiều dài làm việc từng ống tủy; tạo hình thuôn đều bằng trâm máy quay Ni-Ti.','TREATMENT',3,0,'Ghi nhận chính xác chiều dài làm việc từng ống tủy, ống tủy tạo hình thuôn liên tục.',1,25,NULL,0,'ACTIVE',0.00,NULL,NULL,'ENDODONTICS'),(100,30,NULL,'B4','Bơm rửa sát khuẩn & đặt thuốc nội nha (nếu chia buổi)','Bơm rửa luân phiên NaOCl 2.5% và EDTA 17% kết hợp kích hoạt siêu âm, lau khô côn giấy; đặt Ca(OH)2 và hàn tạm nếu cần theo dõi nhiều buổi.','TREATMENT',4,0,'Ống tủy sạch mùn ngà, dịch bơm trong, không còn dịch tiết hay mùi hôi.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'ENDODONTICS'),(101,30,NULL,'B5','Thử côn Gutta Percha, hàn bít 3D & chụp phim kiểm tra','Thử côn chính đạt cảm giác khít chóp (tug-back), bít kín ống tủy 3 chiều với xi măng nội nha, chụp X-quang kiểm tra sau bít và hàn kín thân răng.','TREATMENT',5,0,'Phim X-quang kiểm tra ống tủy bít kín đặc sát chóp sinh học, không thiếu/thừa.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'ENDODONTICS'),(102,30,NULL,'B6','Kiểm tra khớp cắn & tư vấn phục hình bảo vệ răng','Kiểm tra khớp cắn tránh sang chấn, kê đơn giảm đau/kháng viêm nếu cần và tư vấn chụp mão sứ bảo vệ răng hàm đã chữa tủy.','FOLLOW_UP',6,0,'Răng ổn định không đau gõ, bệnh nhân nắm rõ kế hoạch phục hình bảo vệ.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(103,31,NULL,'B1','Khám chỉnh nha, chụp ảnh trong/ngoài mặt & lấy dấu mẫu hàm','Đánh giá khớp cắn Angle, độ chen chúc, đường giữa, thẩm mỹ khuôn mặt; chụp bộ ảnh chỉnh nha chuẩn và lấy dấu/scan 3D mẫu hàm nghiên cứu.','CLINICAL',1,0,'Hoàn tất bộ hồ sơ ảnh và mẫu hàm nghiên cứu chỉnh nha.',0,25,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(104,31,NULL,'B2','Chụp & phân tích phim Panorama + Cephalometric','Chỉ định chụp phim toàn cảnh & sọ nghiêng, đo vẽ các chỉ số xương/răng (SNA, SNB, ANB, trục răng cửa) để lập kế hoạch di chuyển răng.','PARACLINICAL',2,0,'Có bản phân tích phim đầy đủ và xác định mục tiêu điều trị rõ ràng.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(105,31,NULL,'B3','Thống nhất phác đồ chỉnh nha & tiền xử lý răng miệng','Trình bày kế hoạch chỉnh nha chi tiết (có/không nhổ răng, minivis, thời gian dự kiến), ký cam kết và hoàn tất lấy cao răng/hàn răng sâu trước gắn mắc cài.','DECISION',3,0,'Bệnh nhân đồng thuận phác đồ, khoang miệng sạch khỏe sẵn sàng gắn mắc cài.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(106,31,NULL,'B4','Gắn mắc cài kim loại tự buộc & lắp dây cung NiTi khởi đầu','Đánh bóng bề mặt men, Etching, Bonding, định vị chính xác từng mắc cài kim loại tự buộc 2 hàm, chiếu đèn cố định và luồn dây cung NiTi đàn hồi đóng nắp khóa.','TREATMENT',4,0,'Toàn bộ mắc cài định vị chuẩn trục, bám chắc chắn, dây cung trượt êm trong rãnh khóa.',1,60,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(107,31,NULL,'B5','Hướng dẫn vệ sinh & lập lịch tái khám siết chỉnh định kỳ','Hướng dẫn dùng bàn chải kẽ, máy tăm nước, sáp chỉnh nha giảm cọ xát và hẹn tái khám định kỳ 4–6 tuần/lần để thay dây cung, kiểm soát dịch chuyển răng.','FOLLOW_UP',5,0,'Bệnh nhân nắm vững cách chăm sóc khí cụ và lịch tái khám hàng tháng.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(108,32,NULL,'B1','Khám lâm sàng đánh giá cao răng & lợi','Dùng gương và thám châm xác định phân bố cao răng, kiểm tra viêm lợi/túi nha chu và cho súc miệng sát khuẩn.','CLINICAL',1,0,'Đánh giá đầy đủ tình trạng cao răng và mô nha chu.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(109,32,NULL,'B2','Lấy cao răng siêu âm toàn hàm','Thực hiện lấy cao răng bằng đầu rung siêu âm kết hợp nước làm mát, làm sạch từng vùng hàm trên và hàm dưới.','TREATMENT',2,0,'Sạch hoàn toàn cao răng bề mặt và dưới viền lợi.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(110,32,NULL,'B3','Đánh bóng, sát khuẩn & hướng dẫn vệ sinh','Đánh bóng bề mặt răng, bơm rửa sát khuẩn vùng lợi, kiểm tra cầm máu và tư vấn lịch lấy cao định kỳ 6 tháng/lần.','FOLLOW_UP',3,0,'Bề mặt răng nhẵn sạch, vùng lợi ổn định, không chảy máu kéo dài.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(111,33,NULL,'B1','Khám lâm sàng, chụp phim quanh chóp & gây tê','Khám đánh giá mức độ viêm/hoại tử tủy, chụp phim X-quang xác định hình thể ống tủy & vùng quanh chóp, gây tê vô cảm.','CLINICAL',1,0,'Vô cảm tốt, phim thấy rõ toàn bộ chân răng và vùng quanh chóp.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(112,33,NULL,'B2','Mở tủy, lấy tủy & đo chiều dài làm việc','Cách ly răng, mở đường vào buồng tủy, lấy sạch mô tủy viêm/hoại tử và đo chiều dài làm việc bằng Apex Locator.','TREATMENT',2,0,'Xác định chính xác chiều dài làm việc ống tủy, đường vào thông thoáng.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'ENDODONTICS'),(113,33,NULL,'B3','Tạo hình ống tủy & bơm rửa sát khuẩn','Tạo hình thuôn đều ống tủy bằng trâm tay/trâm máy Ni-Ti kết hợp bơm rửa luân phiên NaOCl 2.5% và nước muối sinh lý, lau khô bằng côn giấy.','TREATMENT',3,0,'Ống tủy sạch, khô, không chảy máu/dịch tiết và không còn mùi hôi.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'ENDODONTICS'),(114,33,NULL,'B4','Hàn bít ống tủy, chụp phim kiểm tra & hàn phục hồi','Thử côn Gutta Percha khít chóp, hàn bít ống tủy bằng xi măng nội nha, chụp phim kiểm tra kết quả bít và hàn kín thân răng.','TREATMENT',4,0,'Ống tủy bít kín sát chóp trên phim kiểm tra, miếng hàn thân răng kín khít.',1,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'ENDODONTICS'),(115,34,NULL,'B1','Khám lâm sàng, chụp X-quang & vô cảm','Đánh giá đau/gõ/lung lay, chụp X-quang quanh chóp khảo sát số lượng và độ cong chân răng, tiến hành gây tê vùng/tại chỗ.','CLINICAL',1,0,'Phim rõ cấu trúc chân răng, bệnh nhân vô cảm hoàn toàn.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(116,34,NULL,'B2','Mở tủy & xác định đầy đủ các lỗ ống tủy','Cách ly răng, mở trần buồng tủy triệt để và thăm dò xác định toàn bộ các lỗ ống tủy chính/phụ trên sàn tủy.','TREATMENT',2,0,'Tìm đủ tất cả các lỗ ống tủy, bảo toàn nguyên vẹn sàn buồng tủy.',1,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'ENDODONTICS'),(117,34,NULL,'B3','Đo chiều dài làm việc & tạo hình từng ống tủy','Đo chiều dài làm việc từng ống tủy bằng máy định vị chóp, sửa soạn tạo hình thuôn đều bằng hệ thống trâm quay Ni-Ti.','TREATMENT',3,0,'Ghi nhận bảng chiều dài làm việc đầy đủ các ống tủy, tạo hình đúng độ thuôn.',1,25,NULL,0,'ACTIVE',0.00,NULL,NULL,'ENDODONTICS'),(118,34,NULL,'B4','Bơm rửa kích hoạt & đặt thuốc sát trùng ống tủy','Bơm rửa kỹ bằng NaOCl 2.5% / EDTA 17%, kích hoạt làm sạch mùn ngà; đặt thuốc sát khuẩn Ca(OH)2 và hàn tạm nếu điều trị nhiều lần.','TREATMENT',4,0,'Hệ thống ống tủy sạch, hết dịch tiết, hết triệu chứng đau gõ.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'ENDODONTICS'),(119,34,NULL,'B5','Hàn bít kín 3D, chụp phim kiểm tra & tư vấn phục hình','Thử côn chính từng ống tủy, lèn bít kín bằng Gutta Percha & Sealer, chụp phim X-quang kiểm tra và hàn tái tạo thân răng.','TREATMENT',5,0,'Tất cả các ống tủy bít kín đặc sát chóp trên phim X-quang kiểm tra.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'ENDODONTICS'),(120,35,NULL,'B1','Khám lâm sàng & chụp phim đánh giá nguyên nhân thất bại','Chụp phim X-quang/CBCT đánh giá chất lượng bít tủy cũ, ống tủy bỏ sót, chốt chân răng, dụng cụ gãy hoặc tổn thương thấu quang quanh chóp.','CLINICAL',1,0,'Xác định rõ nguyên nhân viêm tái phát và tiên lượng bảo tồn răng.',1,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(121,35,NULL,'B2','Mở đường vào & tháo bỏ vật liệu bít ống tủy cũ','Tháo phục hình/miếng hàn cũ (và chốt nếu có), dùng dung môi làm mềm kết hợp trâm tháo tủy lấy sạch toàn bộ Gutta Percha cũ đến sát chóp.','TREATMENT',2,0,'Lấy sạch hoàn toàn vật liệu bít cũ, thông suốt lại tới vùng chóp chân răng.',1,25,NULL,0,'ACTIVE',0.00,NULL,NULL,'ENDODONTICS'),(122,35,NULL,'B3','Tìm ống tủy bỏ sót, đo lại chiều dài & tạo hình lại','Kiểm tra tìm ống tủy phụ bị bỏ sót, đo lại chiều dài làm việc bằng Apex Locator và tạo hình làm sạch thành ngà nhiễm khuẩn.','TREATMENT',3,0,'Thông suốt tất cả các ống tủy, ghi nhận chính xác chiều dài làm việc mới.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'ENDODONTICS'),(123,35,NULL,'B4','Bơm rửa khử khuẩn mạnh & đặt thuốc nội nha theo dõi','Bơm rửa kỹ NaOCl 2.5% + EDTA 17% + CHX 2% (trung hòa đúng quy trình), đặt thuốc Ca(OH)2 nội ống tủy và hẹn tái khám đánh giá hết triệu chứng.','TREATMENT',4,0,'Hết đau gõ, hết lỗ dò/sưng nề, ống tủy khô sạch hoàn toàn.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'ENDODONTICS'),(124,35,NULL,'B5','Hàn bít lại ống tủy 3D, chụp phim & tái tạo thân răng','Thử côn khít chóp, bít kín bằng xi măng Bioceramic/Resin, chụp phim kiểm tra độ đặc khít và tái tạo cùi răng chuẩn bị phục hình.','TREATMENT',5,0,'Phim kiểm tra bít kín toàn bộ hệ thống ống tủy sát chóp, hẹn theo dõi lành thương xương.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'ENDODONTICS'),(125,36,NULL,'B1','Khám đánh giá xoang sâu & kiểm tra tủy răng','Xác định vị trí, kích thước, độ sâu xoang sâu; loại trừ viêm tủy cấp/hoại tử tủy trước khi hàn trực tiếp.','CLINICAL',1,0,'Xác nhận răng đủ điều kiện hàn bảo tồn, chọn vật liệu hàn phù hợp.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(126,36,NULL,'B2','Làm sạch tổ chức sâu & tạo hình xoang hàn','Mở rộng bộc lộ xoang sâu, lấy sạch ngà sâu bằng mũi khoan/cây nạo ngà, sát khuẩn xoang, lót đáy bảo vệ tủy (nếu sâu sát tủy) và cách ly khô.','TREATMENT',2,0,'Xoang sạch ngà mủn, đáy xoang được bảo vệ tốt và cách ly nước bọt hoàn toàn.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(127,36,NULL,'B3','Đặt vật liệu hàn & tạo hình mặt nhai','Xử lý bề mặt (Etching/Bonding nếu dùng Composite hoặc trộn GIC đúng tỷ lệ), đặt vật liệu vào xoang, trùng hợp và tạo hình giải phẫu răng.','TREATMENT',3,0,'Vật liệu hàn kín khít bờ xoang, phục hồi tốt hình thể răng.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(128,36,NULL,'B4','Mài chỉnh khớp cắn, đánh bóng & dặn dò','Kiểm tra khớp cắn bằng giấy cắn, đánh bóng bề mặt miếng hàn và hướng dẫn bệnh nhân theo dõi cảm giác ăn nhai.','FOLLOW_UP',4,0,'Khớp cắn chuẩn, miếng hàn nhẵn mịn, không đau cộm khi ăn nhai.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(129,37,NULL,'B1','Khám men răng, tư vấn vị trí & chọn kích cỡ đá','Kiểm tra bề mặt men răng gắn đá không bị sâu/mòn, tư vấn vị trí hài hòa đường cười và cho bệnh nhân chọn loại/kích thước đá.','CLINICAL',1,0,'Xác định chính xác vị trí gắn đá trên răng FDI và bệnh nhân đồng ý.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(130,37,NULL,'B2','Làm sạch, đánh bóng & xử lý bề mặt men răng','Làm sạch bề mặt răng bằng bột đánh bóng không dầu, cách ly khô bằng bông gòn, bôi gel Etching 15–20 giây, rửa sạch và bôi keo Bonding.','TREATMENT',2,0,'Bề mặt men răng sạch khô tuyệt đối, sẵn sàng liên kết keo gắn.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(131,37,NULL,'B3','Gắn đá nha khoa, chiếu đèn & đánh bóng viền','Đặt lượng nhỏ Composite lỏng lên vị trí đã đánh dấu, đặt đá đúng góc bắt sáng, chiếu đèn LED quang trùng hợp 30–40 giây và lấy sạch keo thừa quanh viền.','FOLLOW_UP',3,0,'Đá bám chắc chắn, bề mặt xung quanh trơn láng không cộm môi, dặn dò chăm sóc.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(132,38,NULL,'B1','Khám sàng lọc, làm sạch bề mặt & so màu trước tẩy','Kiểm tra đảm bảo không còn sâu răng hở, mòn cổ răng nặng hay viêm nướu cấp; đánh bóng sạch mảng bám và chụp ảnh so màu răng ban đầu theo bảng VITA.','CLINICAL',1,0,'Ghi nhận tông màu ban đầu (VD: A3/A3.5), xác nhận đủ điều kiện tẩy trắng.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(133,38,NULL,'B2','Đeo kính bảo hộ, banh miệng & cách ly bảo vệ nướu','Đeo kính chắn tia Plasma cho bệnh nhân, đặt banh miệng, bôi dưỡng môi và phủ lớp gel cách ly nướu (Gingival Barrier) chiếu đèn cứng kín viền lợi.','TREATMENT',2,0,'Toàn bộ mô mềm và viền nướu được che chắn kín hoàn toàn, không hở kẽ.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(134,38,NULL,'B3','Bôi thuốc tẩy trắng & chiếu đèn Plasma (2–3 chu kỳ)','Phủ đều gel tẩy trắng chuyên dụng lên mặt ngoài các răng vùng cười, chiếu đèn Plasma kích hoạt 15–20 phút/chu kỳ (lặp lại 2–3 chu kỳ tùy đáp ứng), theo dõi cảm giác ê buốt.','TREATMENT',3,0,'Hoàn tất đủ chu kỳ chiếu đèn an toàn, bệnh nhân không bỏng nướu hay ê buốt quá mức.',0,35,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(135,38,NULL,'B4','Làm sạch thuốc, bôi gel chống ê buốt & so màu sau tẩy','Hút sạch thuốc tẩy, gỡ lớp cách ly nướu, rửa sạch khoang miệng, bôi gel chống ê buốt (Fluor/ACP), so màu răng sau tẩy và dặn kiêng thực phẩm sậm màu 48 giờ.','FOLLOW_UP',4,0,'Màu răng bật sáng rõ (2–3 tông), mô nướu khỏe, bệnh nhân nắm rõ chế độ ăn sau tẩy.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(136,39,NULL,'B1','Khám răng sữa, đánh giá tiêu chân & ổn định tâm lý trẻ','Giao tiếp nhẹ nhàng tạo hợp tác cho trẻ, khám mức độ sâu/viêm tủy răng sữa và chụp X-quang (nếu cần) kiểm tra mầm răng vĩnh viễn bên dưới.','CLINICAL',1,0,'Xác nhận răng sữa còn chỉ định bảo tồn, mầm răng vĩnh viễn an toàn.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(137,39,NULL,'B2','Gây tê nhẹ nhàng, mở tủy & lấy tủy buồng/chân răng','Bôi tê bề mặt trước khi gây tê tại chỗ, mở buồng tủy, lấy sạch mô tủy viêm (lấy tủy buồng hoặc toàn phần tùy mức độ), cầm máu và bơm rửa nhẹ nhàng.','TREATMENT',2,0,'Lấy sạch mô tủy tổn thương, kiểm soát chảy máu tốt, trẻ hợp tác an toàn.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'ENDODONTICS'),(138,39,NULL,'B3','Hàn bít bằng vật liệu tự tiêu chuyên dụng cho răng sữa','Lau khô ống tủy, đặt vật liệu hàn tủy tự tiêu sinh học (Metapex/Vitapex hoặc ZOE) tương thích với quá trình tiêu chân sinh lý của răng sữa.','TREATMENT',3,0,'Bít kín buồng/ống tủy bằng vật liệu tự tiêu, không đẩy quá chóp ảnh hưởng mầm răng.',1,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'ENDODONTICS'),(139,39,NULL,'B4','Hàn phục hồi thân răng & dặn dò phụ huynh','Hàn kín thân răng bằng GIC/Composite (hoặc chỉ định chụp thép nếu mất mô lớn), kiểm tra khớp cắn và hướng dẫn phụ huynh theo dõi lịch thay răng.','FOLLOW_UP',4,0,'Miếng hàn kín khít, trẻ ăn nhai thoải mái, hẹn tái khám định kỳ 3–6 tháng.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(140,40,NULL,'B1','Khám răng sữa, kiểm tra răng vĩnh viễn & trấn an trẻ','Đánh giá độ lung lay răng sữa, vị trí mầm răng vĩnh viễn đang mọc và giải thích nhẹ nhàng giúp trẻ hợp tác.','CLINICAL',1,0,'Xác định đúng răng sữa cần nhổ và mức độ vô cảm phù hợp.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(141,40,NULL,'B2','Gây tê bề mặt/tại chỗ & nhổ răng sữa nhẹ nhàng','Sát khuẩn vùng nhổ, bôi gel tê bề mặt (hoặc gây tê nhẹ nếu chân răng chưa tiêu hết), dùng kìm nhổ răng sữa lấy trọn vẹn răng tránh ảnh hưởng mầm răng dưới.','TREATMENT',2,0,'Lấy trọn răng sữa an toàn, không sót mảnh vỡ và không tổn thương mầm răng vĩnh viễn.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(142,40,NULL,'B3','Cầm máu & dặn dò chăm sóc sau nhổ','Cho trẻ cắn gạc vô khuẩn 15–20 phút, kiểm tra ổ răng ngừng chảy máu và hướng dẫn phụ huynh chế độ ăn mềm, tránh súc miệng mạnh trong 24 giờ đầu.','FOLLOW_UP',3,0,'Ổ răng cầm máu tốt, phụ huynh nắm rõ hướng dẫn chăm sóc tại nhà.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(143,41,NULL,'B1','Khám lâm sàng & xác định vị trí chân răng sữa','Đánh giá tình trạng chân răng sữa còn sót, mức độ viêm quanh chân răng và tương quan với mầm răng vĩnh viễn (chụp X-quang nếu nghi ngờ).','CLINICAL',1,0,'Xác định rõ số lượng chân răng sót và phương án lấy an toàn.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(144,41,NULL,'B2','Gây tê tại chỗ & lấy sạch chân răng sữa','Bôi tê, gây tê tại chỗ liều phù hợp cân nặng trẻ; dùng bẩy nhỏ/kìm chuyên dụng lấy cẩn thận toàn bộ chân răng sữa, không đưa sâu chạm mầm răng vĩnh viễn.','TREATMENT',2,0,'Lấy sạch toàn bộ chân răng sữa, bơm rửa sạch ổ răng nhẹ nhàng.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(145,41,NULL,'B3','Cầm máu & hướng dẫn theo dõi cho phụ huynh','Đặt gạc vô khuẩn cho trẻ cắn chặt 20–30 phút, kiểm tra cầm máu ổn định và kê thuốc (nếu có viêm) cùng lời dặn chăm sóc.','FOLLOW_UP',3,0,'Cầm máu hoàn toàn, trẻ tỉnh táo ổn định sau thủ thuật.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(146,42,NULL,'B1','Khám xoang sâu răng sữa & tạo hợp tác với trẻ','Áp dụng kỹ thuật Tell-Show-Do giúp trẻ thoải mái, khám xác định mức độ sâu men/ngà răng sữa và kiểm tra loại trừ viêm tủy.','CLINICAL',1,0,'Xác nhận răng sữa đủ điều kiện hàn bảo tồn và chọn vật liệu GIC/Composite.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(147,42,NULL,'B2','Làm sạch tổ chức sâu & cách ly răng','Loại bỏ nhẹ nhàng tổ chức ngà sâu mủn bằng cây nạo ngà hoặc tay khoan tốc độ thích hợp, rửa sạch xoang và cách ly bằng bông cuộn khô.','TREATMENT',2,0,'Xoang sạch ngà sâu, không phạm buồng tủy răng sữa.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(148,42,NULL,'B3','Hàn phục hồi, chỉnh khớp cắn & dặn dò vệ sinh','Đặt vật liệu GIC/Composite trám kín xoang sâu, mài chỉnh khớp cắn nhẵn mịn và hướng dẫn phụ huynh chải răng, hạn chế đồ ngọt ban đêm.','FOLLOW_UP',3,0,'Miếng hàn kín khít, không cộm cắn, phụ huynh hiểu cách phòng sâu răng tái phát.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(149,43,NULL,'B1','Khám đánh giá ổ áp xe & tình trạng toàn thân trẻ','Kiểm tra vị trí, kích thước, độ mềm hóa của khối áp xe lợi, đo thân nhiệt trẻ và xác định răng nguyên nhân gây nhiễm trùng.','CLINICAL',1,0,'Xác định khối áp xe đã khu trú mềm hóa, đủ chỉ định chích dẫn lưu.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(150,43,NULL,'B2','Sát khuẩn, gây tê & chích rạch dẫn lưu mủ','Sát khuẩn vùng lợi, bôi tê/gây tê vòng quanh ổ áp xe, dùng dao mổ rạch đường nhỏ tại điểm thấp nhất của ổ áp xe, ép nhẹ dẫn lưu sạch mủ và bơm rửa nước muối sinh lý.','TREATMENT',2,0,'Thoát mủ triệt để, giảm căng tức rõ rệt, bơm rửa sạch khoang áp xe.',1,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(151,43,NULL,'B3','Cầm máu, kê đơn & hẹn xử trí răng nguyên nhân','Kiểm tra cầm máu tại vết rạch, kê đơn kháng sinh/giảm đau theo cân nặng (nếu cần) và hẹn tái khám xử trí răng sữa nguyên nhân sau khi hết sưng cấp.','FOLLOW_UP',3,0,'Cầm máu tốt, phụ huynh nắm rõ liều thuốc và lịch tái khám sau 2–3 ngày.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(152,44,NULL,'B1','Khám sàng lọc sâu răng & làm sạch bề mặt răng','Kiểm tra toàn bộ 2 cung hàm phát hiện đốm trắng mất khoáng/sâu răng sớm; đánh bóng làm sạch mảng bám bề mặt răng bằng bàn chải mềm/chổi cước.','CLINICAL',1,0,'Bề mặt men răng sạch mảng bám để tăng tối đa hấp thu ion Fluor.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(153,44,NULL,'B2','Áp khay Gel Fluor / bôi Vecni Fluor bảo vệ men','Chọn khay xốp vừa cung hàm trẻ, bơm lượng Gel Fluor tiêu chuẩn (không quá đầy tránh nuốt), đặt khay 2 hàm kết hợp hút nước bọt liên tục trong 4 phút.','TREATMENT',2,0,'Toàn bộ bề mặt răng tiếp xúc đều với Gel Fluor, trẻ không nuốt thuốc.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(154,44,NULL,'B3','Hút sạch thuốc dư & dặn dò sau bôi Fluor','Tháo khay, hướng dẫn trẻ nhổ sạch gel thừa (không súc miệng nước ngay), dặn kiêng ăn uống và không đánh răng trong 30–60 phút sau thủ thuật.','FOLLOW_UP',3,0,'Hoàn tất dự phòng Fluor an toàn, hẹn lặp lại định kỳ 3–6 tháng/lần.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(155,45,NULL,'B1','Khám răng sữa & chọn cỡ chụp thép phù hợp','Đánh giá mức độ mất mô răng hàm sữa, tình trạng tủy/chân răng và đo khoảng gần-xa để lựa chọn kích cỡ chụp kim loại phù hợp.','CLINICAL',1,0,'Xác định đúng chỉ định chụp SSC và dự kiến kích cỡ chụp chuẩn.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(156,45,NULL,'B2','Gây tê & sửa soạn răng sữa','Gây tê tại chỗ, hạ thấp mặt nhai 1–1.5mm và tách kẽ mặt gần-xa tạo khoảng lắp chụp, bo tròn các góc sắc bảo tồn tối đa mô răng.','TREATMENT',2,0,'Cùi răng sữa đủ khoảng nhai và kẽ bên, không còn điểm cản trở lắp chụp.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(157,45,NULL,'B3','Thử chụp, uốn viền cổ răng & kiểm tra khớp cắn','Thử chụp kim loại lên răng, cắt chỉnh độ cao viền cổ răng dưới nướu nhẹ (~1mm), bấm ôm khít viền cổ bằng kìm chuyên dụng và kiểm tra khớp cắn.','TREATMENT',3,0,'Chụp ôm khít có tiếng \'click\', bờ chụp không làm trắng nướu kéo dài và khớp cắn đều.',1,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(158,45,NULL,'B4','Gắn cố định chụp bằng GIC & dặn dò phụ huynh','Làm khô răng và lòng chụp, gắn cố định bằng xi măng GIC, lấy sạch xi măng dư vùng kẽ răng/viền lợi bằng chỉ nha khoa và dặn dò chăm sóc.','FOLLOW_UP',4,0,'Chụp gắn chắc chắn, sạch xi măng dư, trẻ ăn nhai bình thường.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(159,46,NULL,'B1','Khám đánh giá sống hàm, khớp cắn & tư vấn thiết kế hàm','Khám tình trạng mất răng từng phần, đánh giá răng trụ, khoảng mất răng, mô nha chu và thiết kế vị trí móc cho hàm bán phần nhựa cứng.','CLINICAL',1,0,'Xác định rõ thiết kế nền hàm, vị trí răng mất/răng trụ và bệnh nhân đồng thuận kế hoạch phục hình.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(160,46,NULL,'B2','Lấy dấu hàm, ghi khớp cắn & gửi xưởng Labo','Lấy dấu 2 hàm chính xác bằng Alginate/Silicone, ghi dấu khớp cắn, so màu răng thật và gửi phiếu xưởng Labo thiết kế nền hàm & móc.','TREATMENT',2,0,'Dấu hàm rõ ngách hành lang và vùng nâng đỡ, xác định đúng màu răng & phiếu đặt Labo đầy đủ.',0,25,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(161,46,NULL,'B3','Thử hàm sáp hàm bán phần nhựa cứng trên miệng','Thử hàm răng cắm trên sáp: kiểm tra thẩm mỹ đường cười, phát âm, kích thước dọc, độ vững ổn và khớp cắn trước khi ép nhựa hoàn thiện.','TREATMENT',3,0,'Khớp cắn cân đối 2 bên, thẩm mỹ hài hòa, không bập bênh; gửi Labo ép nhựa hoàn thiện.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(162,46,NULL,'B4','Giao hàm, mài chỉnh điểm cấn & hướng dẫn sử dụng','Lắp hàm hoàn thiện, kiểm tra độ lưu giữ, mài chỉnh điểm cấn niêm mạc và khớp cắn bằng giấy cắn. Hướng dẫn cách tháo lắp, vệ sinh và bảo quản hàm giả.','FOLLOW_UP',4,0,'Hàm lắp êm, không cấn đau, ăn nhai ổn định; hẹn tái khám kiểm tra sau 3–7 ngày.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(163,47,NULL,'B1','Khám đánh giá sống hàm, khớp cắn & tư vấn thiết kế hàm','Khám toàn diện sống hàm mất răng toàn bộ, đánh giá độ tiêu xương, niêm mạc nâng đỡ và tương quan 2 hàm cho hàm toàn phần nhựa cứng.','CLINICAL',1,0,'Xác định rõ thiết kế nền hàm, vị trí răng mất/răng trụ và bệnh nhân đồng thuận kế hoạch phục hình.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(164,47,NULL,'B2','Lấy dấu hàm, ghi khớp cắn & gửi xưởng Labo','Lấy dấu sơ khởi bằng Alginate, chế tác khay cá nhân, lấy dấu sau cùng và ghi tương quan trung tâm, kích thước dọc cắn khớp, chọn màu & kích thước răng.','TREATMENT',2,0,'Dấu hàm rõ ngách hành lang và vùng nâng đỡ, xác định đúng màu răng & phiếu đặt Labo đầy đủ.',0,25,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(165,47,NULL,'B3','Thử hàm sáp hàm toàn phần nhựa cứng trên miệng','Thử hàm răng cắm trên sáp: kiểm tra thẩm mỹ đường cười, phát âm, kích thước dọc, độ vững ổn và khớp cắn trước khi ép nhựa hoàn thiện.','TREATMENT',3,0,'Khớp cắn cân đối 2 bên, thẩm mỹ hài hòa, không bập bênh; gửi Labo ép nhựa hoàn thiện.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(166,47,NULL,'B4','Giao hàm, mài chỉnh điểm cấn & hướng dẫn sử dụng','Lắp hàm hoàn thiện, kiểm tra độ lưu giữ, mài chỉnh điểm cấn niêm mạc và khớp cắn bằng giấy cắn. Hướng dẫn cách tháo lắp, vệ sinh và bảo quản hàm giả.','FOLLOW_UP',4,0,'Hàm lắp êm, không cấn đau, ăn nhai ổn định; hẹn tái khám kiểm tra sau 3–7 ngày.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(167,48,NULL,'B1','Khám đánh giá sống hàm, khớp cắn & tư vấn thiết kế hàm','Khám tình trạng mất răng từng phần, đánh giá răng trụ, khoảng mất răng, mô nha chu và thiết kế vị trí móc cho hàm bán phần nền nhựa dẻo.','CLINICAL',1,0,'Xác định rõ thiết kế nền hàm, vị trí răng mất/răng trụ và bệnh nhân đồng thuận kế hoạch phục hình.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(168,48,NULL,'B2','Lấy dấu hàm, ghi khớp cắn & gửi xưởng Labo','Lấy dấu 2 hàm chính xác bằng Alginate/Silicone, ghi dấu khớp cắn, so màu răng thật và gửi phiếu xưởng Labo thiết kế nền hàm & móc.','TREATMENT',2,0,'Dấu hàm rõ ngách hành lang và vùng nâng đỡ, xác định đúng màu răng & phiếu đặt Labo đầy đủ.',0,25,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(169,48,NULL,'B3','Thử hàm sáp hàm bán phần nền nhựa dẻo trên miệng','Thử hàm răng cắm trên sáp: kiểm tra thẩm mỹ đường cười, phát âm, kích thước dọc, độ vững ổn và khớp cắn trước khi ép nhựa hoàn thiện.','TREATMENT',3,0,'Khớp cắn cân đối 2 bên, thẩm mỹ hài hòa, không bập bênh; gửi Labo ép nhựa hoàn thiện.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(170,48,NULL,'B4','Giao hàm, mài chỉnh điểm cấn & hướng dẫn sử dụng','Lắp hàm hoàn thiện, kiểm tra độ lưu giữ, mài chỉnh điểm cấn niêm mạc và khớp cắn bằng giấy cắn. Hướng dẫn cách tháo lắp, vệ sinh và bảo quản hàm giả.','FOLLOW_UP',4,0,'Hàm lắp êm, không cấn đau, ăn nhai ổn định; hẹn tái khám kiểm tra sau 3–7 ngày.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(171,49,NULL,'B1','Khám đánh giá sống hàm, khớp cắn & tư vấn thiết kế hàm','Khám toàn diện sống hàm mất răng toàn bộ, đánh giá độ tiêu xương, niêm mạc nâng đỡ và tương quan 2 hàm cho hàm toàn phần nền nhựa dẻo.','CLINICAL',1,0,'Xác định rõ thiết kế nền hàm, vị trí răng mất/răng trụ và bệnh nhân đồng thuận kế hoạch phục hình.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(172,49,NULL,'B2','Lấy dấu hàm, ghi khớp cắn & gửi xưởng Labo','Lấy dấu sơ khởi bằng Alginate, chế tác khay cá nhân, lấy dấu sau cùng và ghi tương quan trung tâm, kích thước dọc cắn khớp, chọn màu & kích thước răng.','TREATMENT',2,0,'Dấu hàm rõ ngách hành lang và vùng nâng đỡ, xác định đúng màu răng & phiếu đặt Labo đầy đủ.',0,25,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(173,49,NULL,'B3','Thử hàm sáp hàm toàn phần nền nhựa dẻo trên miệng','Thử hàm răng cắm trên sáp: kiểm tra thẩm mỹ đường cười, phát âm, kích thước dọc, độ vững ổn và khớp cắn trước khi ép nhựa hoàn thiện.','TREATMENT',3,0,'Khớp cắn cân đối 2 bên, thẩm mỹ hài hòa, không bập bênh; gửi Labo ép nhựa hoàn thiện.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(174,49,NULL,'B4','Giao hàm, mài chỉnh điểm cấn & hướng dẫn sử dụng','Lắp hàm hoàn thiện, kiểm tra độ lưu giữ, mài chỉnh điểm cấn niêm mạc và khớp cắn bằng giấy cắn. Hướng dẫn cách tháo lắp, vệ sinh và bảo quản hàm giả.','FOLLOW_UP',4,0,'Hàm lắp êm, không cấn đau, ăn nhai ổn định; hẹn tái khám kiểm tra sau 3–7 ngày.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(175,50,NULL,'B1','Khám hàm cũ & đánh giá vị trí mất răng mới','Kiểm tra độ khít sát và độ bền của nền hàm tháo lắp cũ, đánh giá khoảng mất răng cần bổ sung và so màu răng tương đồng.','CLINICAL',1,0,'Xác nhận nền hàm cũ đủ điều kiện sửa chữa và chọn đúng màu/hình thể răng thêm.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(176,50,NULL,'B2','Lấy dấu mang hàm & gửi xưởng Labo ép thêm răng','Lấy dấu Alginate mang theo hàm tháo lắp đang đeo trên miệng, lấy dấu hàm đối diện, ghi khớp cắn và chuyển Labo thực hiện thêm răng.','TREATMENT',2,0,'Dấu mang hàm chính xác vị trí mất răng, đã lập phiếu Labo đầy đủ.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(177,50,NULL,'B3','Lắp kiểm tra hàm sau sửa chữa & chỉnh khớp cắn','Thử hàm đã thêm răng trên miệng, kiểm tra độ khít sát, màu sắc đồng nhất, mài chỉnh khớp cắn và đánh bóng bàn giao.','FOLLOW_UP',3,0,'Răng thêm vững chắc, khớp cắn êm, không cấn lợi.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(178,51,NULL,'B1','Khám hàm giả & đánh giá răng trụ đặt móc mới','Kiểm tra độ lỏng lẻo của hàm tháo lắp, đánh giá tình trạng răng trụ dự kiến đặt móc (độ vững, mô nha chu, vùng lẹm lưu giữ).','CLINICAL',1,0,'Chọn đúng răng trụ khỏe mạnh và loại móc phù hợp nền hàm.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(179,51,NULL,'B2','Lấy dấu mang hàm & gửi Labo chế tác gắn móc','Lấy dấu hàm mang theo hàm giả cũ đảm bảo rõ cổ răng trụ, gửi phiếu Labo uốn/đúc móc và cố định vào nền hàm.','TREATMENT',2,0,'Dấu rõ vùng răng trụ đặt móc, phiếu Labo ghi rõ vị trí thiết kế móc.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(180,51,NULL,'B3','Thử độ lưu giữ, chỉnh móc & bàn giao hàm','Lắp thử hàm, kiểm tra lực ôm móc vừa đủ (tháo lắp dễ dàng, không bật lỏng khi ăn nhai), không gây cấn khớp và bàn giao bệnh nhân.','FOLLOW_UP',3,0,'Hàm lưu giữ chắc chắn hơn, không đau răng trụ hay trầy niêm mạc.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(181,52,NULL,'B1','Khám tiền phẫu, đo sinh hiệu & đọc phim X-quang','Đánh giá tiền sử toàn thân, huyết áp, mạch; đọc phim X-quang xác định vị trí, hình thể chân răng lạc chỗ và tương quan với chân răng kế cận.','CLINICAL',1,0,'Đủ điều kiện tiểu phẫu, nắm rõ liên quan giải phẫu vùng răng lạc chỗ.',1,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(182,52,NULL,'B2','Sát khuẩn phẫu trường & gây tê vô cảm','Sát khuẩn trong/ngoài miệng bằng Povidone-Iodine, gây tê vùng và tại chỗ quanh răng lạc chỗ, kiểm tra dấu hiệu vô cảm hoàn toàn.','TREATMENT',2,0,'Vùng phẫu thuật vô khuẩn và vô cảm hoàn toàn.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(183,52,NULL,'B3','Tạo vạt (nếu cần), nhổ răng lạc chỗ & làm sạch ổ răng','Bóc tách dây chằng/tạo vạt niêm mạc, mở xương tối thiểu (nếu kẹt), lấy trọn vẹn răng lạc chỗ an toàn không gây lung lay răng lân cận; nạo sạch và bơm rửa ổ răng.','TREATMENT',3,0,'Lấy trọn răng lạc chỗ, răng kế cận nguyên vẹn, ổ răng sạch dị vật.',1,25,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(184,52,NULL,'B4','Khâu đóng vạt, cầm máu & kê đơn dặn dò hậu phẫu','Khâu kín vạt (nếu có rạch), cho cắn gạc cầm máu 30–45 phút, kê đơn kháng sinh/giảm đau và hẹn tái khám cắt chỉ sau 7 ngày.','FOLLOW_UP',4,0,'Cầm máu ổn định, bệnh nhân nắm rõ chế độ chườm lạnh, ăn uống và lịch cắt chỉ.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(185,53,NULL,'B1','Khám tiền phẫu, đánh giá phim Panorama/CBCT 3D','Kiểm tra sinh hiệu, tiền sử bệnh lý/đông máu; đọc phim 2D/3D xác định độ sâu răng ngầm, hướng mọc và khoảng cách tới cấu trúc giải phẫu quan trọng (thần kinh, xoang, chân răng lân cận).','CLINICAL',1,0,'Xác định chính xác vị trí 3D răng ngầm, bệnh nhân ký cam kết phẫu thuật.',1,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(186,53,NULL,'B2','Sát khuẩn, gây tê sâu & tạo vạt niêm mạc màng xương','Sát khuẩn vô trùng, gây tê vùng/tại chỗ hiệu quả; rạch tạo vạt toàn phần bộc lộ bề mặt xương phủ trên răng ngầm.','TREATMENT',2,0,'Vô cảm hoàn toàn, trường phẫu thuật bộc lộ rõ ràng, vạt nguyên vẹn.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(187,53,NULL,'B3','Mở cửa sổ xương, chia cắt & lấy răng ngầm','Dùng mũi khoan phẫu thuật/Piezotome có nước muối lạnh làm mát mở cửa sổ xương, cắt chia thân/chân răng nếu kẹt và lấy trọn vẹn răng ngầm cùng bao răng.','TREATMENT',3,0,'Lấy trọn răng ngầm và nang/bao răng, không làm tổn thương dây thần kinh hay răng kế cận.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(188,53,NULL,'B4','Làm sạch ổ xương, khâu đóng vạt & dặn dò hậu phẫu','Mài nhẵn gờ xương sắc, bơm rửa sạch bằng nước muối sinh lý, khâu khép vạt kín, cắn gạc cầm máu, kê đơn và hẹn tái khám cắt chỉ sau 7 ngày.','FOLLOW_UP',4,0,'Ổ phẫu thuật sạch, vạt khâu kín cầm máu tốt, hoàn tất đơn thuốc hậu phẫu.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(189,54,NULL,'B1','Khám tiền phẫu, đo sinh hiệu & đọc phim khảo sát xoang hàm','Kiểm tra huyết áp, bệnh lý toàn thân; đọc phim Panorama/CBCT đánh giá thế mọc răng 8 trên và tương quan chân răng với đáy xoang hàm trên.','CLINICAL',1,0,'Xác định rõ thế mọc và khoảng cách đáy xoang hàm, bệnh nhân đồng thuận thủ thuật.',1,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(190,54,NULL,'B2','Sát khuẩn & gây tê thần kinh ổ răng trên sau','Sát khuẩn khoang miệng, gây tê thần kinh ổ răng trên sau kết hợp gây tê khẩu cái lớn, chờ 3–5 phút kiểm tra vô cảm.','TREATMENT',2,0,'Vô cảm hoàn toàn vùng răng khôn hàm trên.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(191,54,NULL,'B3','Bóc tách, nhổ răng khôn hàm trên & kiểm tra đáy xoang','Tách nướu/tạo vạt (nếu lệch ngầm), dùng bẩy và kìm kiểm soát lực nhẹ nhàng lấy trọn răng 8 trên tránh vỡ lồi củ; kiểm tra nghiệm pháp thổi mũi loại trừ thông xoang.','TREATMENT',3,0,'Lấy trọn răng khôn hàm trên, đáy ổ răng nguyên vẹn không thông xoang hàm.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(192,54,NULL,'B4','Làm sạch ổ răng, khâu cầm máu & dặn dò hậu phẫu','Bơm rửa ổ răng, đặt vật liệu cầm máu/khâu khép vạt nếu cần, cắn gạc 45 phút, kê đơn thuốc và hướng dẫn không xì mũi mạnh/hút ống hút trong tuần đầu.','FOLLOW_UP',4,0,'Cầm máu ổn định, phát hành đơn thuốc và hẹn tái khám kiểm tra sau 7 ngày.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(193,55,NULL,'B1','Khám tiền phẫu, đo huyết áp & đọc phim ống thần kinh','Khai thác tiền sử, đo sinh hiệu; đọc phim Panorama/CBCT 3D đánh giá góc nghiêng răng 8 dưới, hình thể chân răng và khoảng cách tới ống thần kinh răng dưới.','CLINICAL',1,0,'Sinh hiệu ổn định, xác định chính xác tương quan dây thần kinh, ký cam kết phẫu thuật.',1,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(194,55,NULL,'B2','Sát khuẩn & gây tê gai Spix + thần kinh má','Sát khuẩn phẫu trường, gây tê thần kinh huyệt răng dưới (gai Spix), thần kinh lưỡi và thần kinh má; kiểm tra dấu hiệu tê nửa môi cằm cùng bên.','TREATMENT',2,0,'Bệnh nhân mất hoàn toàn cảm giác đau vùng răng 8 hàm dưới.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(195,55,NULL,'B3','Rạch tạo vạt, mở xương & cắt thân chia chân răng','Rạch tạo vạt niêm mạc màng xương, mở xương giải phóng điểm kẹt bằng mũi khoan phẫu thuật/Piezotome có nước mát, chia cắt thân/chân răng và lấy từng phần an toàn.','TREATMENT',3,0,'Lấy trọn răng khôn hàm dưới, bảo tồn tối đa xương ổ, răng số 7 và dây thần kinh.',1,25,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(196,55,NULL,'B4','Làm sạch ổ răng, khâu đóng vạt & cầm máu','Nạo sạch mô hạt/mảnh vụn, bơm rửa nước muối sinh lý vô khuẩn, đặt gạc cầm máu/màng PRF (nếu chỉ định) và khâu đóng vạt bằng chỉ phẫu thuật.','TREATMENT',4,0,'Ổ răng sạch, vạt khâu kín áp sát, cầm máu tốt khi cắn gạc.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(197,55,NULL,'B5','Kê đơn hậu phẫu & hẹn tái khám cắt chỉ sau 7 ngày','Kê đơn kháng sinh, giảm đau, chống phù nề; hướng dẫn chườm lạnh 24h đầu, ăn nguội mềm và hẹn tái khám cắt chỉ kiểm tra lành thương.','FOLLOW_UP',5,0,'Bệnh nhân tỉnh táo, cầm máu ổn định, nắm rõ hướng dẫn chăm sóc hậu phẫu.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(198,56,NULL,'B1','Đánh giá tổn thương, loại trừ gãy xương & dị vật','Kiểm tra sinh hiệu, đánh giá kích thước/độ sâu vết thương phần mềm vùng hàm mặt, loại trừ tổn thương ống tuyến nước bọt, dây thần kinh mặt và gãy xương kèm theo.','CLINICAL',1,0,'Xác định rõ phạm vi vết thương không thiếu tổ chức, không bỏ sót tổn thương phối hợp.',1,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(199,56,NULL,'B2','Vô cảm, rửa sạch vết thương & cắt lọc tiết kiệm','Gây tê tại chỗ/vùng, bơm rửa nhiều lần bằng nước muối sinh lý và dung dịch sát khuẩn nhẹ, lấy sạch dị vật và cắt lọc tiết kiệm mô dập nát bảo tồn tối đa thẩm mỹ.','TREATMENT',2,0,'Vết thương sạch hoàn toàn dị vật, kiểm soát tốt các điểm chảy máu.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(200,56,NULL,'B3','Khâu đóng vết thương theo lớp giải phẫu thẩm mỹ','Khâu phục hồi các mốc giải phẫu (đường viền môi, niêm mạc, cơ) bằng chỉ tự tiêu lớp sâu và chỉ thẩm mỹ mảnh (5-0/6-0) lớp da/niêm mạc ngoài đảm bảo mép vết thương khớp phẳng.','TREATMENT',3,0,'Các lớp giải phẫu đóng kín khít, không căng kéo hay lệch mốc thẩm mỹ.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(201,56,NULL,'B4','Băng ép vô khuẩn, kê đơn & hẹn cắt chỉ','Sát khuẩn băng ép nhẹ vết khâu, kê kháng sinh/giảm đau/tiêm phòng uốn ván (nếu chỉ định) và hẹn thay băng, cắt chỉ sau 5–7 ngày.','FOLLOW_UP',4,0,'Vết khâu khô sạch, bệnh nhân ổn định và nắm rõ lịch thay băng/cắt chỉ.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(202,57,NULL,'B1','Khám đánh giá trật khớp 1 bên/2 bên & loại trừ gãy lồi cầu','Đánh giá triệu chứng há miệng không ngậm lại được, vị trí lồi cầu trước lồi khớp, khai thác nguyên nhân (ngáp rộng/chấn thương) và chụp X-quang nếu nghi gãy xương.','CLINICAL',1,0,'Xác định chính xác sai khớp thái dương hàm cấp, loại trừ gãy xương hàm dưới.',1,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(203,57,NULL,'B2','Thư giãn cơ nhai & thực hiện thủ thuật nắn khớp Nélaton','Bệnh nhân ngồi tư thế tựa đầu vững, bác sĩ bọc gạc 2 ngón cái đặt lên mặt nhai răng hàm lớn hàm dưới, ấn từ từ xuống dưới – ra sau rồi xoay cằm lên trên đưa lồi cầu về hõm khớp.','TREATMENT',2,0,'Lồi cầu trở về đúng hõm khớp, bệnh nhân ngậm khít khớp cắn trung tâm tự nhiên.',1,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(204,57,NULL,'B3','Cố định băng cằm đỉnh & dặn dò phòng trật tái phát','Đặt băng cố định cằm–đỉnh (băng Barton) hạn chế há miệng rộng trong 3–5 ngày, kê thuốc giãn cơ/giảm đau nếu cần và hướng dẫn ăn mềm, tránh ngáp to.','FOLLOW_UP',3,0,'Khớp cắn ổn định, giảm đau rõ rệt, bệnh nhân hiểu cách giữ khớp tránh tái trật.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(205,58,NULL,'B1','Khám vùng lợi chùm & đánh giá thế mọc răng','Kiểm tra mức độ sưng viêm lợi chùm, kiểm tra răng khôn mọc thẳng đủ khoảng (qua lâm sàng/X-quang) đảm bảo chỉ định cắt lợi chùm phù hợp.','CLINICAL',1,0,'Xác định rõ chỉ định cắt lợi chùm, không còn áp xe lan tỏa cấp tính.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(206,58,NULL,'B2','Sát khuẩn & gây tê tại chỗ vùng lợi chùm','Bơm rửa làm sạch túi lợi chùm bằng nước muối sinh lý/Betadine pha loãng và tiến hành gây tê thấm tại chỗ quanh vùng vạt lợi.','TREATMENT',2,0,'Phẫu trường sạch và bệnh nhân vô cảm hoàn toàn.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(207,58,NULL,'B3','Cắt bỏ phần lợi chùm bằng dao phẫu thuật/dao điện/Laser','Cắt gọn toàn bộ phần vạt lợi che phủ mặt nhai bộc lộ hoàn toàn thân răng, tạo đường viền lợi thẩm mỹ và cầm máu tại chỗ.','TREATMENT',3,0,'Mặt nhai răng bộc lộ hoàn toàn, mép cắt sắc gọn và cầm máu tốt.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(208,58,NULL,'B4','Bơm rửa sát khuẩn & hướng dẫn vệ sinh hậu phẫu','Đặt gạc cầm máu nhẹ, kê dung dịch súc miệng sát khuẩn/thuốc giảm đau nếu cần và dặn vệ sinh nhẹ nhàng vùng cắt lợi.','FOLLOW_UP',4,0,'Vùng phẫu thuật cầm máu ổn định, hẹn kiểm tra sau 5–7 ngày.',0,5,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(209,59,NULL,'B1','Khám khớp cắn, chụp ảnh & lấy dấu mẫu hàm 2 hàm','Đánh giá sai lệch khớp cắn, tương quan 2 hàm, chụp ảnh lâm sàng và lấy dấu/scan mẫu hàm nghiên cứu.','CLINICAL',1,0,'Đủ dữ liệu lâm sàng và mẫu hàm 2 hàm ban đầu.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(210,59,NULL,'B2','Đọc phim Panorama & Cephalometric lập phác đồ','Phân tích phim X-quang toàn cảnh & sọ nghiêng, đánh giá chân răng, xương ổ và xây dựng phác đồ nắn chỉnh 2 hàm.','PARACLINICAL',2,0,'Hoàn thiện phác đồ điều trị và thống nhất kế hoạch với bệnh nhân.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(211,59,NULL,'B3','Gắn mắc cài thép 02 hàm & cố định dây cung ban đầu','Làm sạch bề mặt men, xử lý Etching/Bonding, gắn chuẩn xác hệ thống mắc cài thép trên 2 cung hàm, lắp dây cung khởi đầu và cố định bằng chun/chỉ thép.','TREATMENT',3,0,'Mắc cài 2 hàm gắn chắc chắn đúng vị trí giải phẫu, dây cung cố định an toàn.',1,60,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(212,59,NULL,'B4','Hướng dẫn chăm sóc & tái khám điều chỉnh lực định kỳ','Hướng dẫn vệ sinh răng miệng, chế độ ăn uống khi đeo mắc cài và lên lịch tái khám siết chỉnh mỗi 3–4 tuần.','FOLLOW_UP',4,0,'Bệnh nhân hiểu rõ cách chăm sóc khí cụ và lịch hẹn tái khám kế tiếp.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(213,60,NULL,'B1','Khám lâm sàng, chụp ảnh thẩm mỹ & lấy dấu mẫu hàm','Đánh giá sai lệch khớp cắn, đường cười, thẩm mỹ mặt nghiêng; chụp bộ ảnh chỉnh nha và lấy dấu 2 hàm.','CLINICAL',1,0,'Hoàn thiện dữ liệu lâm sàng và mẫu hàm nghiên cứu.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(214,60,NULL,'B2','Phân tích phim chỉnh nha & lập kế hoạch điều trị','Đọc phim Panorama và Cephalometric, tính toán khoảng thiếu/thừa, kế hoạch di chuyển răng và tư vấn ưu/nhược điểm chăm sóc mắc cài sứ.','PARACLINICAL',2,0,'Hoàn tất phác đồ chỉnh nha và đồng thuận điều trị.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'XRAY'),(215,60,NULL,'B3','Gắn mắc cài sứ thẩm mỹ 02 hàm & lắp dây cung','Xử lý bề mặt men răng chuẩn xác, gắn hệ thống mắc cài sứ 2 hàm (kiểm soát tránh chạm cắn răng đối diện gây mẻ sứ), lắp dây cung và cố định.','TREATMENT',3,0,'Mắc cài sứ gắn đúng vị trí, không cộm khớp cắn, đảm bảo độ bám dính tối ưu.',1,60,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(216,60,NULL,'B4','Dặn dò bảo vệ mắc cài sứ & hẹn tái khám định kỳ','Hướng dẫn vệ sinh, tránh cắn đồ cứng làm vỡ mắc cài sứ, hạn chế thực phẩm nhuộm màu chun buộc và hẹn tái khám định kỳ 4 tuần/lần.','FOLLOW_UP',4,0,'Bệnh nhân nắm vững cách bảo quản mắc cài sứ và lịch tái khám.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(217,61,NULL,'B1','Kiểm tra ổn định khớp cắn sau chỉnh nha','Đánh giá độ lồng múi khớp cắn, độ phẳng đường cong Spee, tính thẩm mỹ cung răng và tình trạng sạch keo men răng sau tháo mắc cài.','CLINICAL',1,0,'Xác nhận kết quả chỉnh nha đạt chuẩn để chuyển sang giai đoạn duy trì.',0,10,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(218,61,NULL,'B2','Lấy dấu/Scan cung hàm & chế tác khí cụ duy trì','Lấy dấu Alginate/Silicone hoặc scan 3D chính xác 01 hàm, gửi xưởng Labo ép máng duy trì trong suốt/hàm Hawley hoặc chuẩn bị dây duy trì mặt trong.','TREATMENT',2,0,'Dấu hàm chính xác hoàn toàn, đã đặt chế tác khí cụ duy trì phù hợp.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(219,61,NULL,'B3','Lắp/gắn khí cụ duy trì & hướng dẫn thời gian đeo','Thử độ khít sát khay duy trì (hoặc gắn cố định thanh duy trì mặt trong bằng Composite lỏng), kiểm tra khớp cắn và hướng dẫn lịch đeo, vệ sinh & tái khám kiểm tra định kỳ.','FOLLOW_UP',3,0,'Khí cụ duy trì khít sát thoải mái, không cộm cắn, bệnh nhân hiểu rõ lịch đeo duy trì.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(220,62,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(221,62,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','So màu răng bằng bảng màu VITA, gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng bảo tồn mô răng theo chỉ định phục hình Orodent Bleach Zirconia (sườn kết hợp đắp sứ thẩm mỹ), tạo đường hoàn tất bờ vai/bờ cong.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(222,62,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone hoặc quét kỹ thuật số 3D, ghi dấu khớp cắn, làm răng tạm bảo vệ cùi và gửi phiếu Labo chế tác mão/cầu sứ Orodent Bleach Zirconia.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(223,62,NULL,'B4','Thử phục hình Orodent Bleach Zirconia & kiểm tra khớp cắn','Tháo răng tạm, làm sạch cùi, thử mão sứ Orodent Bleach Zirconia: kiểm tra độ khít sát đường hoàn tất, tiếp điểm kẽ răng, màu sắc thẩm mỹ và điều chỉnh khớp cắn chính xác.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(224,62,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(225,63,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(226,63,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','So màu răng bằng bảng màu VITA, gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng bảo tồn mô răng theo chỉ định phục hình Orodent Bleach Zirconia Full (nguyên khối (Full Contour)), tạo đường hoàn tất bờ vai/bờ cong.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(227,63,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone hoặc quét kỹ thuật số 3D, ghi dấu khớp cắn, làm răng tạm bảo vệ cùi và gửi phiếu Labo chế tác mão/cầu sứ Orodent Bleach Zirconia Full.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(228,63,NULL,'B4','Thử phục hình Orodent Bleach Zirconia Full & kiểm tra khớp cắn','Tháo răng tạm, làm sạch cùi, thử mão sứ Orodent Bleach Zirconia Full: kiểm tra độ khít sát đường hoàn tất, tiếp điểm kẽ răng, màu sắc thẩm mỹ và điều chỉnh khớp cắn chính xác.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(229,63,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(230,64,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(231,64,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','So màu răng bằng bảng màu VITA, gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng bảo tồn mô răng theo chỉ định phục hình Orodent White Matt Zirconia (sườn kết hợp đắp sứ thẩm mỹ), tạo đường hoàn tất bờ vai/bờ cong.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(232,64,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone hoặc quét kỹ thuật số 3D, ghi dấu khớp cắn, làm răng tạm bảo vệ cùi và gửi phiếu Labo chế tác mão/cầu sứ Orodent White Matt Zirconia.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(233,64,NULL,'B4','Thử phục hình Orodent White Matt Zirconia & kiểm tra khớp cắn','Tháo răng tạm, làm sạch cùi, thử mão sứ Orodent White Matt Zirconia: kiểm tra độ khít sát đường hoàn tất, tiếp điểm kẽ răng, màu sắc thẩm mỹ và điều chỉnh khớp cắn chính xác.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(234,64,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(235,65,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(236,65,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','So màu răng bằng bảng màu VITA, gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng bảo tồn mô răng theo chỉ định phục hình Orodent White Matt Zirconia Full (nguyên khối (Full Contour)), tạo đường hoàn tất bờ vai/bờ cong.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(237,65,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone hoặc quét kỹ thuật số 3D, ghi dấu khớp cắn, làm răng tạm bảo vệ cùi và gửi phiếu Labo chế tác mão/cầu sứ Orodent White Matt Zirconia Full.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(238,65,NULL,'B4','Thử phục hình Orodent White Matt Zirconia Full & kiểm tra khớp cắn','Tháo răng tạm, làm sạch cùi, thử mão sứ Orodent White Matt Zirconia Full: kiểm tra độ khít sát đường hoàn tất, tiếp điểm kẽ răng, màu sắc thẩm mỹ và điều chỉnh khớp cắn chính xác.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(239,65,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(240,66,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(241,66,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','So màu răng bằng bảng màu VITA, gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng bảo tồn mô răng theo chỉ định phục hình Orodent High Translucent Zirconia (sườn kết hợp đắp sứ thẩm mỹ), tạo đường hoàn tất bờ vai/bờ cong.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(242,66,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone hoặc quét kỹ thuật số 3D, ghi dấu khớp cắn, làm răng tạm bảo vệ cùi và gửi phiếu Labo chế tác mão/cầu sứ Orodent High Translucent Zirconia.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(243,66,NULL,'B4','Thử phục hình Orodent High Translucent Zirconia & kiểm tra khớp cắn','Tháo răng tạm, làm sạch cùi, thử mão sứ Orodent High Translucent Zirconia: kiểm tra độ khít sát đường hoàn tất, tiếp điểm kẽ răng, màu sắc thẩm mỹ và điều chỉnh khớp cắn chính xác.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(244,66,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(245,67,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(246,67,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','So màu răng bằng bảng màu VITA, gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng bảo tồn mô răng theo chỉ định phục hình Orodent High Translucent Zirconia Full (nguyên khối (Full Contour)), tạo đường hoàn tất bờ vai/bờ cong.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(247,67,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone hoặc quét kỹ thuật số 3D, ghi dấu khớp cắn, làm răng tạm bảo vệ cùi và gửi phiếu Labo chế tác mão/cầu sứ Orodent High Translucent Zirconia Full.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(248,67,NULL,'B4','Thử phục hình Orodent High Translucent Zirconia Full & kiểm tra khớp cắn','Tháo răng tạm, làm sạch cùi, thử mão sứ Orodent High Translucent Zirconia Full: kiểm tra độ khít sát đường hoàn tất, tiếp điểm kẽ răng, màu sắc thẩm mỹ và điều chỉnh khớp cắn chính xác.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(249,67,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(250,68,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(251,68,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','So màu răng bằng bảng màu VITA, gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng bảo tồn mô răng theo chỉ định phục hình Orodent Gold Zirconia (sườn kết hợp đắp sứ thẩm mỹ), tạo đường hoàn tất bờ vai/bờ cong.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(252,68,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone hoặc quét kỹ thuật số 3D, ghi dấu khớp cắn, làm răng tạm bảo vệ cùi và gửi phiếu Labo chế tác mão/cầu sứ Orodent Gold Zirconia.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(253,68,NULL,'B4','Thử phục hình Orodent Gold Zirconia & kiểm tra khớp cắn','Tháo răng tạm, làm sạch cùi, thử mão sứ Orodent Gold Zirconia: kiểm tra độ khít sát đường hoàn tất, tiếp điểm kẽ răng, màu sắc thẩm mỹ và điều chỉnh khớp cắn chính xác.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(254,68,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(255,69,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(256,69,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','So màu răng bằng bảng màu VITA, gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng bảo tồn mô răng theo chỉ định phục hình Orodent Gold Zirconia Full (nguyên khối (Full Contour)), tạo đường hoàn tất bờ vai/bờ cong.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(257,69,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone hoặc quét kỹ thuật số 3D, ghi dấu khớp cắn, làm răng tạm bảo vệ cùi và gửi phiếu Labo chế tác mão/cầu sứ Orodent Gold Zirconia Full.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(258,69,NULL,'B4','Thử phục hình Orodent Gold Zirconia Full & kiểm tra khớp cắn','Tháo răng tạm, làm sạch cùi, thử mão sứ Orodent Gold Zirconia Full: kiểm tra độ khít sát đường hoàn tất, tiếp điểm kẽ răng, màu sắc thẩm mỹ và điều chỉnh khớp cắn chính xác.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(259,69,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(260,70,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(261,70,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','So màu răng bằng bảng màu VITA, gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng bảo tồn mô răng theo chỉ định phục hình răng sứ Nacera Đức (sườn kết hợp đắp sứ thẩm mỹ), tạo đường hoàn tất bờ vai/bờ cong.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(262,70,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone hoặc quét kỹ thuật số 3D, ghi dấu khớp cắn, làm răng tạm bảo vệ cùi và gửi phiếu Labo chế tác mão/cầu sứ răng sứ Nacera Đức.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(263,70,NULL,'B4','Thử phục hình răng sứ Nacera Đức & kiểm tra khớp cắn','Tháo răng tạm, làm sạch cùi, thử mão sứ răng sứ Nacera Đức: kiểm tra độ khít sát đường hoàn tất, tiếp điểm kẽ răng, màu sắc thẩm mỹ và điều chỉnh khớp cắn chính xác.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(264,70,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(265,71,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(266,71,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','So màu răng bằng bảng màu VITA, gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng bảo tồn mô răng theo chỉ định phục hình răng sứ Nacera Q3 đa lớp (nguyên khối (Full Contour)), tạo đường hoàn tất bờ vai/bờ cong.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(267,71,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone hoặc quét kỹ thuật số 3D, ghi dấu khớp cắn, làm răng tạm bảo vệ cùi và gửi phiếu Labo chế tác mão/cầu sứ răng sứ Nacera Q3 đa lớp.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(268,71,NULL,'B4','Thử phục hình răng sứ Nacera Q3 đa lớp & kiểm tra khớp cắn','Tháo răng tạm, làm sạch cùi, thử mão sứ răng sứ Nacera Q3 đa lớp: kiểm tra độ khít sát đường hoàn tất, tiếp điểm kẽ răng, màu sắc thẩm mỹ và điều chỉnh khớp cắn chính xác.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(269,71,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(270,72,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(271,72,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','So màu răng bằng bảng màu VITA, gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng bảo tồn mô răng theo chỉ định phục hình răng sứ Lava 3M Mỹ (sườn kết hợp đắp sứ thẩm mỹ), tạo đường hoàn tất bờ vai/bờ cong.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(272,72,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone hoặc quét kỹ thuật số 3D, ghi dấu khớp cắn, làm răng tạm bảo vệ cùi và gửi phiếu Labo chế tác mão/cầu sứ răng sứ Lava 3M Mỹ.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(273,72,NULL,'B4','Thử phục hình răng sứ Lava 3M Mỹ & kiểm tra khớp cắn','Tháo răng tạm, làm sạch cùi, thử mão sứ răng sứ Lava 3M Mỹ: kiểm tra độ khít sát đường hoàn tất, tiếp điểm kẽ răng, màu sắc thẩm mỹ và điều chỉnh khớp cắn chính xác.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(274,72,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(275,73,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(276,73,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','So màu răng bằng bảng màu VITA, gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng bảo tồn mô răng theo chỉ định phục hình răng sứ Whitepeak Đức (sườn kết hợp đắp sứ thẩm mỹ), tạo đường hoàn tất bờ vai/bờ cong.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(277,73,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone hoặc quét kỹ thuật số 3D, ghi dấu khớp cắn, làm răng tạm bảo vệ cùi và gửi phiếu Labo chế tác mão/cầu sứ răng sứ Whitepeak Đức.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(278,73,NULL,'B4','Thử phục hình răng sứ Whitepeak Đức & kiểm tra khớp cắn','Tháo răng tạm, làm sạch cùi, thử mão sứ răng sứ Whitepeak Đức: kiểm tra độ khít sát đường hoàn tất, tiếp điểm kẽ răng, màu sắc thẩm mỹ và điều chỉnh khớp cắn chính xác.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(279,73,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(280,74,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(281,74,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','So màu răng bằng bảng màu VITA, gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng bảo tồn mô răng theo chỉ định phục hình răng sứ Zirconia (sườn kết hợp đắp sứ thẩm mỹ), tạo đường hoàn tất bờ vai/bờ cong.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(282,74,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone hoặc quét kỹ thuật số 3D, ghi dấu khớp cắn, làm răng tạm bảo vệ cùi và gửi phiếu Labo chế tác mão/cầu sứ răng sứ Zirconia.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(283,74,NULL,'B4','Thử phục hình răng sứ Zirconia & kiểm tra khớp cắn','Tháo răng tạm, làm sạch cùi, thử mão sứ răng sứ Zirconia: kiểm tra độ khít sát đường hoàn tất, tiếp điểm kẽ răng, màu sắc thẩm mỹ và điều chỉnh khớp cắn chính xác.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(284,74,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(285,75,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(286,75,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','So màu răng bằng bảng màu VITA, gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng bảo tồn mô răng theo chỉ định phục hình răng sứ Zirconia Full (nguyên khối (Full Contour)), tạo đường hoàn tất bờ vai/bờ cong.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(287,75,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone hoặc quét kỹ thuật số 3D, ghi dấu khớp cắn, làm răng tạm bảo vệ cùi và gửi phiếu Labo chế tác mão/cầu sứ răng sứ Zirconia Full.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(288,75,NULL,'B4','Thử phục hình răng sứ Zirconia Full & kiểm tra khớp cắn','Tháo răng tạm, làm sạch cùi, thử mão sứ răng sứ Zirconia Full: kiểm tra độ khít sát đường hoàn tất, tiếp điểm kẽ răng, màu sắc thẩm mỹ và điều chỉnh khớp cắn chính xác.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(289,75,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(290,76,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(291,76,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','So màu răng bằng bảng màu VITA, gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng bảo tồn mô răng theo chỉ định phục hình răng sứ Katana Nhật Bản (sườn kết hợp đắp sứ thẩm mỹ), tạo đường hoàn tất bờ vai/bờ cong.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(292,76,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone hoặc quét kỹ thuật số 3D, ghi dấu khớp cắn, làm răng tạm bảo vệ cùi và gửi phiếu Labo chế tác mão/cầu sứ răng sứ Katana Nhật Bản.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(293,76,NULL,'B4','Thử phục hình răng sứ Katana Nhật Bản & kiểm tra khớp cắn','Tháo răng tạm, làm sạch cùi, thử mão sứ răng sứ Katana Nhật Bản: kiểm tra độ khít sát đường hoàn tất, tiếp điểm kẽ răng, màu sắc thẩm mỹ và điều chỉnh khớp cắn chính xác.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(294,76,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(295,77,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(296,77,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','So màu răng bằng bảng màu VITA, gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng bảo tồn mô răng theo chỉ định phục hình răng sứ Katana Full (nguyên khối (Full Contour)), tạo đường hoàn tất bờ vai/bờ cong.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(297,77,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone hoặc quét kỹ thuật số 3D, ghi dấu khớp cắn, làm răng tạm bảo vệ cùi và gửi phiếu Labo chế tác mão/cầu sứ răng sứ Katana Full.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(298,77,NULL,'B4','Thử phục hình răng sứ Katana Full & kiểm tra khớp cắn','Tháo răng tạm, làm sạch cùi, thử mão sứ răng sứ Katana Full: kiểm tra độ khít sát đường hoàn tất, tiếp điểm kẽ răng, màu sắc thẩm mỹ và điều chỉnh khớp cắn chính xác.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(299,77,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(300,78,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(301,78,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','So màu răng bằng bảng màu VITA, gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng bảo tồn mô răng theo chỉ định phục hình răng sứ HT Smile Đức (sườn kết hợp đắp sứ thẩm mỹ), tạo đường hoàn tất bờ vai/bờ cong.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(302,78,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone hoặc quét kỹ thuật số 3D, ghi dấu khớp cắn, làm răng tạm bảo vệ cùi và gửi phiếu Labo chế tác mão/cầu sứ răng sứ HT Smile Đức.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(303,78,NULL,'B4','Thử phục hình răng sứ HT Smile Đức & kiểm tra khớp cắn','Tháo răng tạm, làm sạch cùi, thử mão sứ răng sứ HT Smile Đức: kiểm tra độ khít sát đường hoàn tất, tiếp điểm kẽ răng, màu sắc thẩm mỹ và điều chỉnh khớp cắn chính xác.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(304,78,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(305,79,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(306,79,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','So màu răng bằng bảng màu VITA, gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng bảo tồn mô răng theo chỉ định phục hình răng sứ Cercon Đức (sườn kết hợp đắp sứ thẩm mỹ), tạo đường hoàn tất bờ vai/bờ cong.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(307,79,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone hoặc quét kỹ thuật số 3D, ghi dấu khớp cắn, làm răng tạm bảo vệ cùi và gửi phiếu Labo chế tác mão/cầu sứ răng sứ Cercon Đức.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(308,79,NULL,'B4','Thử phục hình răng sứ Cercon Đức & kiểm tra khớp cắn','Tháo răng tạm, làm sạch cùi, thử mão sứ răng sứ Cercon Đức: kiểm tra độ khít sát đường hoàn tất, tiếp điểm kẽ răng, màu sắc thẩm mỹ và điều chỉnh khớp cắn chính xác.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(309,79,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(310,80,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(311,80,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','Gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng đạt khoảng phục hình tiêu chuẩn cho phục hình răng sứ kim loại Chrome-Cobalt, tạo đường hoàn tất rõ nét.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(312,80,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone (hoặc scan trong miệng), ghi dấu khớp cắn, chọn màu sắc (nếu có lớp sứ) và gửi phiếu chỉ định xưởng Labo chế tác răng sứ kim loại Chrome-Cobalt.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(313,80,NULL,'B4','Thử phục hình răng sứ kim loại Chrome-Cobalt & kiểm tra khớp cắn','Thử sườn/mão răng sứ kim loại Chrome-Cobalt trên miệng: kiểm tra độ khít sát đường hoàn tất, tiếp điểm bên, khớp cắn tĩnh & động và hình thể giải phẫu.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(314,80,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(315,81,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(316,81,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','Gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng đạt khoảng phục hình tiêu chuẩn cho phục hình răng sứ kim loại Titan, tạo đường hoàn tất rõ nét.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(317,81,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone (hoặc scan trong miệng), ghi dấu khớp cắn, chọn màu sắc (nếu có lớp sứ) và gửi phiếu chỉ định xưởng Labo chế tác răng sứ kim loại Titan.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(318,81,NULL,'B4','Thử phục hình răng sứ kim loại Titan & kiểm tra khớp cắn','Thử sườn/mão răng sứ kim loại Titan trên miệng: kiểm tra độ khít sát đường hoàn tất, tiếp điểm bên, khớp cắn tĩnh & động và hình thể giải phẫu.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(319,81,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(320,82,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(321,82,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','Gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng đạt khoảng phục hình tiêu chuẩn cho phục hình răng sứ kim loại thường, tạo đường hoàn tất rõ nét.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(322,82,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone (hoặc scan trong miệng), ghi dấu khớp cắn, chọn màu sắc (nếu có lớp sứ) và gửi phiếu chỉ định xưởng Labo chế tác răng sứ kim loại thường.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(323,82,NULL,'B4','Thử phục hình răng sứ kim loại thường & kiểm tra khớp cắn','Thử sườn/mão răng sứ kim loại thường trên miệng: kiểm tra độ khít sát đường hoàn tất, tiếp điểm bên, khớp cắn tĩnh & động và hình thể giải phẫu.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(324,82,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(325,83,NULL,'B1','Khám lâm sàng, chụp phim kiểm tra cùi & lập kế hoạch phục hình','Khám tình trạng răng cần phục hình, kiểm tra mô nha chu, khớp cắn; chụp X-quang đánh giá chân răng và mô quanh chóp (đặc biệt răng đã điều trị tủy).','CLINICAL',1,0,'Đánh giá đầy đủ chỉ định phục hình, chân răng & mô nha chu đạt tiêu chuẩn bọc mão.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'CLINICAL_EXAM'),(326,83,NULL,'B2','Mài sửa soạn cùi răng & xử lý mặt tiếp xúc','Gây tê tại chỗ (nếu răng còn tủy), mài sửa soạn cùi răng đạt khoảng phục hình tiêu chuẩn cho phục hình mão kim loại toàn bộ, tạo đường hoàn tất rõ nét.','TREATMENT',2,0,'Cùi răng thuôn đều, không vùng lẹm, đủ khoảng nhai và đường hoàn tất sắc nét liên tục.',1,30,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE'),(327,83,NULL,'B3','Lấy dấu, đặt răng tạm & gửi phiếu xưởng Labo','Đặt chỉ co nướu, lấy dấu 2 thì bằng cao su Silicone (hoặc scan trong miệng), ghi dấu khớp cắn, chọn màu sắc (nếu có lớp sứ) và gửi phiếu chỉ định xưởng Labo chế tác mão kim loại toàn bộ.','TREATMENT',3,0,'Dấu in rõ đường hoàn tất, răng tạm gắn ổn định và đã tạo phiếu đặt hàng xưởng Labo đầy đủ thông số.',0,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(328,83,NULL,'B4','Thử phục hình mão kim loại toàn bộ & kiểm tra khớp cắn','Thử sườn/mão mão kim loại toàn bộ trên miệng: kiểm tra độ khít sát đường hoàn tất, tiếp điểm bên, khớp cắn tĩnh & động và hình thể giải phẫu.','TREATMENT',4,0,'Phục hình khít sát đường hoàn tất, tiếp điểm chặt vừa, không cộm khớp cắn, bệnh nhân hài lòng màu sắc & hình thể.',1,20,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROSTHETICS_LABO'),(329,83,NULL,'B5','Gắn cố định phục hình & dặn dò chăm sóc','Xử lý bề mặt trong phục hình và cùi răng, gắn cố định bằng xi măng gắn chuyên dụng (Resin/GIC), lấy sạch xi măng dư kẽ nướu, kiểm tra lại khớp cắn và hướng dẫn vệ sinh.','FOLLOW_UP',5,0,'Phục hình gắn chắc chắn, sạch xi măng dư, khớp cắn êm ái, bệnh nhân nắm rõ lịch tái khám & bảo hành.',0,15,NULL,0,'ACTIVE',0.00,NULL,NULL,'PROCEDURE');
/*!40000 ALTER TABLE `clinical_workflow_steps` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `clinical_workflow_templates`
--

DROP TABLE IF EXISTS `clinical_workflow_templates`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `clinical_workflow_templates` (
  `template_id` bigint NOT NULL AUTO_INCREMENT,
  `template_code` varchar(30) NOT NULL,
  `template_name` varchar(200) NOT NULL,
  `description` text,
  `service_id` bigint DEFAULT NULL,
  `clinic_id` bigint DEFAULT NULL COMMENT 'NULL = áp dụng toàn chuỗi',
  `status` enum('ACTIVE','DRAFT','INACTIVE') NOT NULL,
  `created_by` bigint DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `combo_id` bigint DEFAULT NULL,
  PRIMARY KEY (`template_id`),
  UNIQUE KEY `uk_cwt_code` (`template_code`),
  KEY `fk_cwt_service` (`service_id`),
  KEY `fk_cwt_branch` (`clinic_id`),
  KEY `FKgtuob65uympc8yrt4rd8657mu` (`combo_id`),
  CONSTRAINT `fk_cwt_branch` FOREIGN KEY (`clinic_id`) REFERENCES `branches` (`branch_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_cwt_service` FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`) ON DELETE SET NULL,
  CONSTRAINT `FKgtuob65uympc8yrt4rd8657mu` FOREIGN KEY (`combo_id`) REFERENCES `service_combos` (`combo_id`)
) ENGINE=InnoDB AUTO_INCREMENT=74 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `clinical_workflow_templates`
--

LOCK TABLES `clinical_workflow_templates` WRITE;
/*!40000 ALTER TABLE `clinical_workflow_templates` DISABLE KEYS */;
INSERT INTO `clinical_workflow_templates` VALUES (2,'QT-NHO-RKHON','Quy trình tiểu phẫu nhổ răng khôn mọc lệch','Quy trình chuẩn 3 bước theo phác đồ Bộ Y tế',19,1,'ACTIVE',1,'2026-11-12 19:34:05','2026-11-12 19:34:05',NULL),(3,'QT-PHUCHINH','Phục hình mão sứ Zirconia','Quy trình phục hình mão răng gồm Khám, X-quang kiểm tra, bước Thử mão (có trường Độ khít) và Gắn cố định.',20,1,'ACTIVE',1,'2026-11-22 08:14:24','2026-11-22 08:14:24',NULL),(4,'QT-XETNGHIEM','Lấy máu xét nghiệm','Dịch vụ cận lâm sàng tiền thủ thuật trước tiểu phẫu hoặc chỉnh nha.',30,1,'ACTIVE',1,'2026-11-22 08:14:24','2026-11-22 08:14:24',NULL),(6,'QT-NIENGRANG','niềng răng','',29,NULL,'ACTIVE',4,'2026-11-22 09:57:49','2026-11-22 09:57:49',NULL),(7,'QT-NHORANG','Nhổ răng','',31,NULL,'ACTIVE',4,'2026-11-22 10:00:25','2026-11-22 11:08:46',NULL),(8,'QT-NHORANGVINHVIEN','nhổ răng vĩnh viễn','',56,NULL,'ACTIVE',4,'2026-11-25 22:37:30','2026-11-28 18:11:12',NULL),(9,'QTKT-NHO-RANG-KHON','Nhổ răng khôn','',31,NULL,'ACTIVE',4,'2026-11-28 17:59:25','2026-11-28 17:59:25',NULL),(10,'QT-XQ-QUANHCHOP','Quy trình Chụp X-quang quanh chóp (Periapical)','Quy trình kỹ thuật chụp phim X-quang quanh chóp khảo sát thân răng, ống tủy và vùng quanh chóp răng.',7,NULL,'ACTIVE',1,'2026-11-28 18:18:49','2026-11-28 18:18:49',NULL),(11,'QT-XQ-PANORAMA','Quy trình Chụp X-quang Panorama toàn cảnh 2 hàm','Quy trình chụp phim toàn cảnh 2 hàm khảo sát hệ thống răng, răng ngầm, khớp thái dương hàm và xoang hàm.',8,NULL,'ACTIVE',1,'2026-11-28 18:18:49','2026-11-28 18:18:49',NULL),(12,'QT-XQ-CBCT-3D','Quy trình Chụp CT ConeBeam 3D khảo sát xương hàm','Quy trình chụp cắt lớp vi tính 3D (CBCT) đo kích thước xương hàm, dây thần kinh răng dưới và xoang hàm.',9,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(13,'QT-XN-MAUDONG','Quy trình Xét nghiệm đông máu cơ bản (PT/APTT/INR)','Quy trình lấy mẫu máu tĩnh mạch và đánh giá chức năng đông cầm máu trước phẫu thuật/tiểu phẫu nha khoa.',10,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(14,'QT-XQ-CEPHALO','Quy trình Chụp phim Cephalometric sọ nghiêng chỉnh nha','Quy trình chụp phim đo sọ nghiêng phục vụ phân tích xương hàm, trục răng và lập phác đồ chỉnh nha.',11,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(15,'QT-MA-CAOVOI','Quy trình Cạo vôi răng & Làm sạch mảng bám','Quy trình cạo vôi răng siêu âm và làm sạch mảng bám bề mặt răng theo chuẩn vô khuẩn nha khoa.',12,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(16,'QT-KHAM-TONGQUAT','Quy trình Khám & Tư vấn nha khoa tổng quát','Quy trình khám tổng quát ngoài mặt, trong miệng, đánh giá sơ đồ răng FDI và tư vấn phác đồ điều trị.',14,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(17,'QT-DV-CAOVOI','Quy trình Lấy cao răng & Đánh bóng siêu âm','Quy trình lấy cao răng siêu âm 2 hàm kết hợp đánh bóng men răng và sát khuẩn khe nướu theo QĐ 3207/QĐ-BYT.',15,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(18,'QT-DV-XQ-QUANH','Quy trình Chụp X-quang quanh chóp kỹ thuật số','Quy trình chụp X-quang quanh chóp bằng cảm biến kỹ thuật số liều tia thấp cho chẩn đoán nội nha & nha chu.',16,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(19,'QT-TRAM-COMPOSITE','Quy trình Trám răng thẩm mỹ Composite 3M','Quy trình hàn phục hồi xoang sâu/mẻ răng thẩm mỹ bằng vật liệu Composite quang trùng hợp chuẩn BYT.',17,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(20,'QT-NOINHA-RHAM','Quy trình Điều trị tủy răng hàm (Nội nha)','Quy trình điều trị nội nha răng hàm nhiều chân bằng máy đo chiều dài chóp và trâm máy Ni-Ti chuẩn quốc tế.',18,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(21,'QT-NIENG-KL-TUBUOC','Quy trình Niềng răng mắc cài kim loại tự buộc','Quy trình chỉnh nha toàn diện bằng hệ thống mắc cài kim loại tự buộc từ thu thập dữ liệu, gắn mắc cài đến tái khám siết lực.',21,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(22,'QT-CV-LAYCAORANG','Quy trình Lấy cao răng siêu âm chuẩn Bộ Y Tế','Quy trình kỹ thuật lấy cao răng siêu âm và dự phòng viêm lợi theo hướng dẫn Bộ Y Tế.',32,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(23,'QT-CV-TUY-1CHAN','Quy trình Điều trị tủy răng 01 chân','Quy trình kỹ thuật điều trị nội nha răng một chân (răng cửa, răng nanh, răng hàm nhỏ 1 ống tủy) theo chuẩn BYT.',33,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(24,'QT-CV-TUY-NHIEUCHAN','Quy trình Điều trị tủy răng nhiều chân','Quy trình kỹ thuật điều trị nội nha răng nhiều chân (răng hàm nhỏ 2 chân, răng hàm lớn 3–4 ống tủy) chuẩn BYT.',34,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(25,'QT-CV-TUY-LAI','Quy trình Điều trị tủy lại (Nội nha tái điều trị)','Quy trình tháo bỏ vật liệu hàn ống tủy cũ, làm sạch nhiễm khuẩn tái phát và hàn bít lại hệ thống ống tủy.',35,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(26,'QT-CV-HANRANGSAU','Quy trình Hàn răng sâu phục hồi thân răng','Quy trình kỹ thuật điều trị sâu răng và hàn phục hồi thân răng theo chuẩn Bộ Y Tế.',36,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(27,'QT-CV-GANDA','Quy trình Gắn đá thẩm mỹ lên răng','Quy trình gắn đá nha khoa thẩm mỹ an toàn, không xâm lấn hoặc xâm lấn tối thiểu bề mặt men răng.',37,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(28,'QT-TAYTRANG-PLASMA','Quy trình Tẩy trắng răng công nghệ đèn Plasma','Quy trình tẩy trắng răng tại phòng khám hoạt hóa bằng ánh sáng đèn Plasma an toàn cho men và nướu.',38,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(29,'QT-TE-TUY-SUA','Quy trình Điều trị tủy răng sữa trẻ em','Quy trình điều trị tủy bảo tồn răng sữa (lấy tủy buồng/tủy toàn phần) giúp giữ khoảng mọc răng vĩnh viễn.',39,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(30,'QT-TE-NHOSUA','Quy trình Nhổ răng sữa trẻ em','Quy trình nhổ răng sữa lung lay hoặc răng sữa cản trở mọc răng vĩnh viễn nhẹ nhàng, không sang chấn.',40,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(31,'QT-TE-NHOCHANSUA','Quy trình Nhổ chân răng sữa còn sót/viêm','Quy trình nhổ chân răng sữa bị sâu vỡ thân, tiêu chân không đều hoặc gây viêm nướu/áp xe.',41,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(32,'QT-TE-HANRANG','Quy trình Hàn răng sâu trẻ em (răng sữa)','Quy trình hàn phục hồi răng sữa sâu bằng vật liệu GIC giải phóng Fluor hoặc Composite giúp bảo tồn răng sữa.',42,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(33,'QT-TE-CHICHAPXE','Quy trình Chích rạch dẫn lưu Áp xe lợi trẻ em','Quy trình xử trí cấp cứu chích rạch dẫn lưu mủ ổ áp xe lợi/quanh chóp ở trẻ em giảm đau và kiểm soát nhiễm trùng.',43,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(34,'QT-TE-GELFLUOR','Quy trình Dự phòng sâu răng bằng Gel Fluor','Quy trình bôi/áp Gel Fluor nồng độ chuyên dụng giúp tái khoáng hóa men răng và phòng ngừa sâu răng cho trẻ em.',44,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(35,'QT-TE-CHUPKL','Quy trình Chụp kim loại (SSC) bảo tồn răng sữa','Quy trình lắp chụp thép không gỉ chế sẵn (Stainless Steel Crown) bảo vệ răng hàm sữa sâu vỡ lớn hoặc đã chữa tủy.',45,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(36,'QT-HL-BP-CUNG','Quy trình Phục hình Hàm giả tháo lắp bán phần nhựa cứng','Quy trình lấy dấu, thử sáp và giao hàm giả tháo lắp bán phần nền nhựa cứng có móc lưu giữ.',46,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(37,'QT-HL-TP-CUNG','Quy trình Phục hình Hàm giả tháo lắp toàn phần nhựa cứng','Quy trình phục hình hàm giả tháo lắp toàn hàm nền nhựa cứng phục hồi chức năng ăn nhai và thẩm mỹ.',47,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(38,'QT-HL-BP-DEO','Quy trình Phục hình Hàm giả tháo lắp bán phần nền nhựa dẻo','Quy trình chế tác hàm tháo lắp bán phần nền nhựa dẻo Biosoft thẩm mỹ, móc cùng màu lợi êm ái.',48,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(39,'QT-HL-TP-DEO','Quy trình Phục hình Hàm giả tháo lắp toàn phần nền nhựa dẻo','Quy trình chế tác hàm tháo lắp toàn phần nền nhựa dẻo nhẹ, bám khít và hạn chế nứt vỡ.',49,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(40,'QT-HL-THEMRANG','Quy trình Sửa chữa thêm răng cho hàm giả tháo lắp','Quy trình lấy dấu mang hàm và gửi Labo bổ sung răng mới vào hàm giả tháo lắp hiện có của bệnh nhân.',50,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(41,'QT-HL-THEMMOC','Quy trình Sửa chữa thêm móc cho hàm giả tháo lắp','Quy trình lấy dấu mang hàm và bổ sung móc lưu giữ giúp tăng độ vững ổn cho hàm giả tháo lắp.',51,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(42,'QT-PT-LACCHO','Quy trình Phẫu thuật nhổ răng lạc chỗ','Quy trình tiểu phẫu nhổ răng mọc lạc chỗ ngoài cung hàm đảm bảo bảo tồn răng kế cận và kiểm soát sang chấn.',52,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(43,'QT-PT-RANGNGAM','Quy trình Phẫu thuật nhổ răng ngầm trong xương','Quy trình phẫu thuật mở xương lấy răng mọc ngầm dưới niêm mạc/trong xương hàm an toàn theo chuẩn BYT.',53,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(44,'QT-PT-KHONTREN','Quy trình Phẫu thuật nhổ răng khôn hàm trên','Quy trình tiểu phẫu nhổ răng số 8 hàm trên kiểm soát biến chứng thông xoang hàm và gãy lồi củ xương hàm trên.',54,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(45,'QT-PT-KHONDUOI','Quy trình Phẫu thuật nhổ răng khôn hàm dưới','Quy trình phẫu thuật nhổ răng số 8 hàm dưới mọc lệch/ngầm bảo vệ dây thần kinh răng dưới và răng số 7.',55,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(46,'QT-PT-VETTHUONGPM','Quy trình Phẫu thuật xử trí vết thương phần mềm hàm mặt','Quy trình cắt lọc, cầm máu và khâu phục hồi thẩm mỹ vết thương phần mềm vùng hàm mặt không thiếu tổ chức.',57,NULL,'ACTIVE',1,'2026-11-28 18:18:50','2026-11-28 18:18:50',NULL),(47,'QT-PT-KHOPTDH','Quy trình Nắn chỉnh sai khớp thái dương hàm','Quy trình thăm khám và thực hiện thủ thuật nắn trật khớp thái dương hàm (phương pháp Nélaton) an toàn.',58,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(48,'QT-PT-CATLOICHUM','Quy trình Tiểu phẫu Cắt lợi chùm (răng khôn/răng mọc)','Quy trình tiểu phẫu cắt bỏ vạt lợi chùm che phủ mặt nhai răng gây đọng thức ăn và viêm tái phát.',59,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(49,'QT-NC-THEP-2HAM','Quy trình Nắn chỉnh răng bằng mắc cài thép 02 hàm','Quy trình chỉnh nha cố định bằng mắc cài thép không gỉ 2 hàm chuẩn lâm sàng.',60,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(50,'QT-NC-SU-2HAM','Quy trình Nắn chỉnh răng bằng mắc cài sứ thẩm mỹ 02 hàm','Quy trình chỉnh nha cố định thẩm mỹ bằng hệ thống mắc cài sứ 2 hàm hài hòa màu răng thật.',61,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(51,'QT-NC-DUYTRI-1HAM','Quy trình Duy trì kết quả chỉnh nha cố định 01 hàm','Quy trình chế tác và lắp hàm duy trì (khay trong suốt/hàm Hawley/thanh duy trì mặt trong) ngăn răng chạy lại sau tháo niềng.',62,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(52,'QT-PH-ORO-BLEACH','Quy trình Phục hình Orodent-Bleach Zirconia','Quy trình kỹ thuật phục hình cố định Orodent Bleach Zirconia: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',63,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(53,'QT-PH-ORO-BL-FULL','Quy trình Phục hình Orodent-Bleach Zirconia full','Quy trình kỹ thuật phục hình cố định Orodent Bleach Zirconia Full: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',64,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(54,'QT-PH-ORO-WMATT','Quy trình Phục hình Orodent-White Matt Zirconia','Quy trình kỹ thuật phục hình cố định Orodent White Matt Zirconia: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',65,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(55,'QT-PH-ORO-WM-FULL','Quy trình Phục hình Orodent-White Matt Zirconia full','Quy trình kỹ thuật phục hình cố định Orodent White Matt Zirconia Full: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',66,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(56,'QT-PH-ORO-HT','Quy trình Phục hình Orodent-High Translucent Zirconia','Quy trình kỹ thuật phục hình cố định Orodent High Translucent Zirconia: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',67,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(57,'QT-PH-ORO-HT-FULL','Quy trình Phục hình Orodent-High Translucent Zirconia full','Quy trình kỹ thuật phục hình cố định Orodent High Translucent Zirconia Full: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',68,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(58,'QT-PH-ORO-GOLD','Quy trình Phục hình Orodent-Gold Zirconia','Quy trình kỹ thuật phục hình cố định Orodent Gold Zirconia: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',69,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(59,'QT-PH-ORO-GD-FULL','Quy trình Phục hình Orodent-Gold Zirconia full','Quy trình kỹ thuật phục hình cố định Orodent Gold Zirconia Full: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',70,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(60,'QT-PH-NACERA','Quy trình Phục hình Nacera','Quy trình kỹ thuật phục hình cố định răng sứ Nacera Đức: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',71,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(61,'QT-PH-NACERA-Q3','Quy trình Phục hình Nacera Q3','Quy trình kỹ thuật phục hình cố định răng sứ Nacera Q3 đa lớp: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',72,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(62,'QT-PH-LAVA-3M','Quy trình Phục hình Lava 3M','Quy trình kỹ thuật phục hình cố định răng sứ Lava 3M Mỹ: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',73,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(63,'QT-PH-WHITEPEAK','Quy trình Phục hình Whitepeak','Quy trình kỹ thuật phục hình cố định răng sứ Whitepeak Đức: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',74,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(64,'QT-PH-ZIRCONIA','Quy trình Phục hình Zirconia','Quy trình kỹ thuật phục hình cố định răng sứ Zirconia: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',75,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(65,'QT-PH-ZIRCONIA-FL','Quy trình Phục hình Zirconia full','Quy trình kỹ thuật phục hình cố định răng sứ Zirconia Full: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',76,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(66,'QT-PH-KATANA','Quy trình Phục hình Katana','Quy trình kỹ thuật phục hình cố định răng sứ Katana Nhật Bản: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',77,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(67,'QT-PH-KATANA-FULL','Quy trình Phục hình Katana full','Quy trình kỹ thuật phục hình cố định răng sứ Katana Full: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',78,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(68,'QT-PH-HT-SMILE','Quy trình Phục hình HT Smile','Quy trình kỹ thuật phục hình cố định răng sứ HT Smile Đức: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',79,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(69,'QT-PH-CERCON','Quy trình Phục hình Cercon','Quy trình kỹ thuật phục hình cố định răng sứ Cercon Đức: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',80,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(70,'QT-PH-SU-CRCO','Quy trình Phục hình Sứ kim loại chrome colbalt','Quy trình kỹ thuật phục hình cố định răng sứ kim loại Chrome-Cobalt: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',81,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(71,'QT-PH-SU-TITAN','Quy trình Phục hình Sứ kim loại Titan','Quy trình kỹ thuật phục hình cố định răng sứ kim loại Titan: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',82,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(72,'QT-PH-SU-THUONG','Quy trình Phục hình Sứ kim loại thường','Quy trình kỹ thuật phục hình cố định răng sứ kim loại thường: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',83,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL),(73,'QT-PH-KL-TOANBO','Quy trình Phục hình Kim loại toàn bộ','Quy trình kỹ thuật phục hình cố định mão kim loại toàn bộ: khám cùi, mài sửa soạn, lấy dấu gửi Labo, thử mão và gắn cố định.',84,NULL,'ACTIVE',1,'2026-11-28 18:18:51','2026-11-28 18:18:51',NULL);
/*!40000 ALTER TABLE `clinical_workflow_templates` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `clinical_workflow_transition_rules`
--

DROP TABLE IF EXISTS `clinical_workflow_transition_rules`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `clinical_workflow_transition_rules` (
  `rule_id` bigint NOT NULL AUTO_INCREMENT,
  `version_id` bigint NOT NULL,
  `from_step_id` bigint NOT NULL,
  `to_step_id` bigint DEFAULT NULL,
  `condition_expression` json DEFAULT NULL,
  `priority_order` int NOT NULL DEFAULT '0',
  `is_default` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`rule_id`),
  KEY `fk_cwtr_ver` (`version_id`),
  KEY `fk_cwtr_from` (`from_step_id`),
  KEY `fk_cwtr_to` (`to_step_id`),
  CONSTRAINT `fk_cwtr_from` FOREIGN KEY (`from_step_id`) REFERENCES `clinical_workflow_steps` (`step_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_cwtr_to` FOREIGN KEY (`to_step_id`) REFERENCES `clinical_workflow_steps` (`step_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_cwtr_ver` FOREIGN KEY (`version_id`) REFERENCES `clinical_workflow_versions` (`version_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `clinical_workflow_transition_rules`
--

LOCK TABLES `clinical_workflow_transition_rules` WRITE;
/*!40000 ALTER TABLE `clinical_workflow_transition_rules` DISABLE KEYS */;
INSERT INTO `clinical_workflow_transition_rules` VALUES (1,2,4,5,'{\"xrayResult\": \"CLEAR\"}',1,1);
/*!40000 ALTER TABLE `clinical_workflow_transition_rules` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `clinical_workflow_versions`
--

DROP TABLE IF EXISTS `clinical_workflow_versions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `clinical_workflow_versions` (
  `version_id` bigint NOT NULL AUTO_INCREMENT,
  `template_id` bigint NOT NULL,
  `version_number` int NOT NULL,
  `status` enum('DRAFT','PUBLISHED','RETIRED') NOT NULL,
  `flow_mode` enum('CONTINUOUS','INTERRUPTIBLE') NOT NULL,
  `effective_from` datetime DEFAULT NULL,
  `effective_to` datetime DEFAULT NULL,
  `change_summary` varchar(500) DEFAULT NULL,
  `created_by` bigint DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `approved_by` bigint DEFAULT NULL,
  `published_at` datetime DEFAULT NULL,
  PRIMARY KEY (`version_id`),
  UNIQUE KEY `uk_cwv` (`template_id`,`version_number`),
  CONSTRAINT `fk_cwv_template` FOREIGN KEY (`template_id`) REFERENCES `clinical_workflow_templates` (`template_id`) ON DELETE RESTRICT
) ENGINE=InnoDB AUTO_INCREMENT=84 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `clinical_workflow_versions`
--

LOCK TABLES `clinical_workflow_versions` WRITE;
/*!40000 ALTER TABLE `clinical_workflow_versions` DISABLE KEYS */;
INSERT INTO `clinical_workflow_versions` VALUES (2,2,1,'PUBLISHED','INTERRUPTIBLE','2026-11-12 00:00:00',NULL,'Phiên bản chuẩn hóa ban đầu',1,'2026-11-12 19:34:05',NULL,'2026-11-12 19:34:05'),(3,3,1,'RETIRED','INTERRUPTIBLE','2026-11-22 08:14:24',NULL,'Khởi tạo chuẩn theo mẫu quy trình 5 khung thao tác',1,'2026-11-22 08:14:24',1,'2026-11-22 08:14:24'),(4,4,1,'PUBLISHED','INTERRUPTIBLE','2026-11-22 08:14:24',NULL,'Khởi tạo chuẩn theo mẫu quy trình 5 khung thao tác',1,'2026-11-22 08:14:24',1,'2026-11-22 08:14:24'),(6,6,1,'RETIRED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',4,'2026-11-22 09:57:49',NULL,'2026-11-22 09:57:49'),(7,7,1,'RETIRED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',4,'2026-11-22 10:00:25',NULL,'2026-11-22 10:00:25'),(8,6,2,'RETIRED','INTERRUPTIBLE',NULL,NULL,'Cập nhật quy trình phiên bản v2',4,'2026-11-22 10:51:56',NULL,'2026-11-22 10:51:56'),(9,3,2,'RETIRED','INTERRUPTIBLE',NULL,NULL,'Cập nhật quy trình phiên bản v2',4,'2026-11-22 11:00:33',NULL,'2026-11-22 11:00:33'),(10,3,3,'RETIRED','INTERRUPTIBLE',NULL,NULL,'Cập nhật quy trình phiên bản v3',4,'2026-11-22 11:03:21',NULL,'2026-11-22 11:03:21'),(11,7,2,'RETIRED','CONTINUOUS',NULL,NULL,'Cập nhật quy trình phiên bản v2',4,'2026-11-22 11:08:46',NULL,'2026-11-22 11:08:46'),(12,3,4,'RETIRED','INTERRUPTIBLE',NULL,NULL,'Cập nhật quy trình phiên bản v4',4,'2026-11-22 11:13:40',NULL,'2026-11-22 11:13:40'),(13,7,3,'PUBLISHED','CONTINUOUS',NULL,NULL,'Cập nhật quy trình phiên bản v3',4,'2026-11-22 11:30:30',NULL,'2026-11-22 11:30:30'),(14,6,3,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Cập nhật quy trình phiên bản v3',4,'2026-11-22 11:33:20',NULL,'2026-11-22 11:33:20'),(15,3,5,'RETIRED','INTERRUPTIBLE',NULL,NULL,'Cập nhật quy trình phiên bản v5',4,'2026-11-22 14:11:10',NULL,'2026-11-22 14:11:10'),(16,3,6,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Cập nhật quy trình phiên bản v6',4,'2026-11-22 14:20:32',NULL,'2026-11-22 14:20:32'),(17,8,1,'RETIRED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',4,'2026-11-25 22:37:30',NULL,'2026-11-25 22:37:30'),(18,9,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',4,'2026-11-28 17:59:25',NULL,'2026-11-28 17:59:25'),(19,8,2,'PUBLISHED','CONTINUOUS',NULL,NULL,'Cập nhật quy trình phiên bản v2',4,'2026-11-28 18:11:12',NULL,'2026-11-28 18:11:12'),(20,10,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:49',NULL,'2026-11-28 18:18:49'),(21,11,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(22,12,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(23,13,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(24,14,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(25,15,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(26,16,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(27,17,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(28,18,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(29,19,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(30,20,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(31,21,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(32,22,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(33,23,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(34,24,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(35,25,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(36,26,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(37,27,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(38,28,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(39,29,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(40,30,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(41,31,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(42,32,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(43,33,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(44,34,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(45,35,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(46,36,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(47,37,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(48,38,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(49,39,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(50,40,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(51,41,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(52,42,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(53,43,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(54,44,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(55,45,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(56,46,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:50',NULL,'2026-11-28 18:18:50'),(57,47,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(58,48,1,'PUBLISHED','CONTINUOUS',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(59,49,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(60,50,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(61,51,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(62,52,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(63,53,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(64,54,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(65,55,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(66,56,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(67,57,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(68,58,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(69,59,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(70,60,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(71,61,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(72,62,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(73,63,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(74,64,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(75,65,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(76,66,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(77,67,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(78,68,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(79,69,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(80,70,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(81,71,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(82,72,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51'),(83,73,1,'PUBLISHED','INTERRUPTIBLE',NULL,NULL,'Khởi tạo quy trình chuẩn Bộ Y Tế',1,'2026-11-28 18:18:51',NULL,'2026-11-28 18:18:51');
/*!40000 ALTER TABLE `clinical_workflow_versions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `comment_bans`
--

DROP TABLE IF EXISTS `comment_bans`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `comment_bans` (
  `ban_id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `banned_by` bigint NOT NULL,
  `reason` varchar(500) NOT NULL,
  `banned_at` datetime NOT NULL,
  `expires_at` datetime DEFAULT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`ban_id`),
  KEY `idx_ban_user_active` (`user_id`,`is_active`),
  KEY `idx_ban_banned_at` (`banned_at`),
  KEY `fk_cb_banned_by` (`banned_by`),
  CONSTRAINT `fk_cb_banned_by` FOREIGN KEY (`banned_by`) REFERENCES `users` (`user_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_cb_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Danh sách cấm bình luận';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `comment_bans`
--

LOCK TABLES `comment_bans` WRITE;
/*!40000 ALTER TABLE `comment_bans` DISABLE KEYS */;
INSERT INTO `comment_bans` VALUES (1,267,1,'Lịch sử cảnh báo spam mẫu (đã hết hiệu lực)','2026-10-13 19:34:06','2026-10-20 19:34:06',0),(2,265,4,'3','2026-11-28 22:03:12','2026-12-05 22:03:12',1);
/*!40000 ALTER TABLE `comment_bans` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `comment_likes`
--

DROP TABLE IF EXISTS `comment_likes`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `comment_likes` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `comment_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_comment_user_like` (`comment_id`,`user_id`),
  KEY `fk_cl_user` (`user_id`),
  CONSTRAINT `fk_cl_comment` FOREIGN KEY (`comment_id`) REFERENCES `comments` (`comment_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_cl_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `comment_likes`
--

LOCK TABLES `comment_likes` WRITE;
/*!40000 ALTER TABLE `comment_likes` DISABLE KEYS */;
INSERT INTO `comment_likes` VALUES (1,1,260);
/*!40000 ALTER TABLE `comment_likes` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `comments`
--

DROP TABLE IF EXISTS `comments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `comments` (
  `comment_id` bigint NOT NULL AUTO_INCREMENT,
  `news_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `parent_comment_id` bigint DEFAULT NULL,
  `content` text NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted_at` datetime DEFAULT NULL,
  `deleted_by` bigint DEFAULT NULL,
  PRIMARY KEY (`comment_id`),
  KEY `idx_comment_news` (`news_id`),
  KEY `idx_comment_user` (`user_id`),
  KEY `idx_comment_parent` (`parent_comment_id`),
  KEY `fk_com_deleted` (`deleted_by`),
  CONSTRAINT `fk_com_deleted` FOREIGN KEY (`deleted_by`) REFERENCES `users` (`user_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_com_news` FOREIGN KEY (`news_id`) REFERENCES `news_articles` (`news_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_com_parent` FOREIGN KEY (`parent_comment_id`) REFERENCES `comments` (`comment_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_com_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Bình luận bài viết';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `comments`
--

LOCK TABLES `comments` WRITE;
/*!40000 ALTER TABLE `comments` DISABLE KEYS */;
INSERT INTO `comments` VALUES (1,1,265,NULL,'Bài viết rất hữu ích, cảm ơn bác sĩ đã hướng dẫn tận tình!','ACTIVE','2026-11-12 19:34:06','2026-11-28 22:03:57',NULL,NULL);
/*!40000 ALTER TABLE `comments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `commission_policies`
--

DROP TABLE IF EXISTS `commission_policies`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `commission_policies` (
  `policy_id` bigint NOT NULL AUTO_INCREMENT,
  `policy_name` varchar(150) NOT NULL,
  `service_id` bigint DEFAULT NULL COMMENT 'NULL = toàn bộ dịch vụ',
  `role_id` bigint DEFAULT NULL,
  `staff_id` bigint DEFAULT NULL,
  `commission_type` enum('FIXED_AMOUNT','PERCENTAGE') NOT NULL,
  `commission_value` decimal(15,2) NOT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`policy_id`),
  KEY `fk_cp_svc` (`service_id`),
  KEY `fk_cp_role` (`role_id`),
  KEY `fk_cp_staff` (`staff_id`),
  CONSTRAINT `fk_cp_role` FOREIGN KEY (`role_id`) REFERENCES `roles` (`role_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_cp_staff` FOREIGN KEY (`staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_cp_svc` FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `commission_policies`
--

LOCK TABLES `commission_policies` WRITE;
/*!40000 ALTER TABLE `commission_policies` DISABLE KEYS */;
INSERT INTO `commission_policies` VALUES (1,'test hoa hồng',5,2,1,'FIXED_AMOUNT',10000.00,0),(2,'test hoa hồng',5,1,1,'FIXED_AMOUNT',4000.00,1),(3,'Hoa hồng tiểu phẫu Bác sĩ 15%',19,NULL,9,'PERCENTAGE',15.00,1),(4,'hoa hồng test',NULL,NULL,NULL,'PERCENTAGE',5.00,1);
/*!40000 ALTER TABLE `commission_policies` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `customer_care_interactions`
--

DROP TABLE IF EXISTS `customer_care_interactions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `customer_care_interactions` (
  `interaction_id` bigint NOT NULL AUTO_INCREMENT,
  `task_id` bigint NOT NULL,
  `profile_id` bigint NOT NULL,
  `staff_id` bigint NOT NULL,
  `channel` enum('IN_PERSON','PHONE_CALL','SMS','ZALO') NOT NULL,
  `contact_result` enum('BUSY','CONNECTED','FAILED','NO_ANSWER','SCHEDULED_APPOINTMENT') NOT NULL,
  `notes` text NOT NULL,
  `next_retry_at` datetime DEFAULT NULL COMMENT 'Lịch hẹn liên hệ lại khi chưa bắt máy (FT18/FT44)',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`interaction_id`),
  KEY `fk_cci_task` (`task_id`),
  KEY `fk_cci_profile` (`profile_id`),
  KEY `fk_cci_staff` (`staff_id`),
  CONSTRAINT `fk_cci_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_cci_staff` FOREIGN KEY (`staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_cci_task` FOREIGN KEY (`task_id`) REFERENCES `customer_care_tasks` (`task_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Lịch sử tương tác chăm sóc khách hàng';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `customer_care_interactions`
--

LOCK TABLES `customer_care_interactions` WRITE;
/*!40000 ALTER TABLE `customer_care_interactions` DISABLE KEYS */;
INSERT INTO `customer_care_interactions` VALUES (1,9,16,11,'PHONE_CALL','CONNECTED','Bệnh nhân phản hồi ổn định, ăn uống bình thường.',NULL,'2026-11-12 19:34:06'),(2,84,43,3,'ZALO','CONNECTED','2dfsaf',NULL,'2026-11-28 22:24:12');
/*!40000 ALTER TABLE `customer_care_interactions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `customer_care_tasks`
--

DROP TABLE IF EXISTS `customer_care_tasks`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `customer_care_tasks` (
  `task_id` bigint NOT NULL AUTO_INCREMENT,
  `task_code` varchar(20) NOT NULL,
  `profile_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `task_type` enum('APPOINTMENT_REMINDER','DOCTOR_LEAVE_RESCHEDULE','MEDICATION_REMINDER','NO_SHOW_RECALL','PAYMENT_REMINDER','POST_TREATMENT_FOLLOWUP') NOT NULL,
  `visit_id` bigint DEFAULT NULL,
  `appointment_id` bigint DEFAULT NULL,
  `prescription_id` bigint DEFAULT NULL COMMENT 'Đơn thuốc cần nhắc dùng thuốc (FT44)',
  `assigned_staff_id` bigint DEFAULT NULL,
  `escalated_to_doctor_id` bigint DEFAULT NULL COMMENT 'Bác sĩ tiếp nhận khi cần hỗ trợ chuyên môn (SCR-44.5)',
  `escalated_at` datetime DEFAULT NULL,
  `due_date` date NOT NULL,
  `status` enum('CANCELLED','COMPLETED','ESCALATED_TO_DOCTOR','IN_PROGRESS','PENDING') NOT NULL,
  `notes` text,
  `doctor_response` text COMMENT 'Phản hồi chuyên môn từ bác sĩ (FT44)',
  `escalated_by_user_id` bigint DEFAULT NULL,
  `escalation_reason` text,
  `installment_id` bigint DEFAULT NULL,
  `last_reminded_at` datetime(6) DEFAULT NULL,
  `leave_request_id` bigint DEFAULT NULL,
  `reminder_stage` varchar(20) DEFAULT NULL,
  PRIMARY KEY (`task_id`),
  UNIQUE KEY `uk_cct_code` (`task_code`),
  UNIQUE KEY `uk_cct_leave_appt` (`leave_request_id`,`appointment_id`,`task_type`),
  UNIQUE KEY `uk_cct_installment` (`installment_id`,`task_type`),
  KEY `idx_cct_assigned` (`assigned_staff_id`,`due_date`,`status`),
  KEY `fk_cct_profile` (`profile_id`),
  KEY `fk_cct_branch` (`branch_id`),
  KEY `fk_cct_visit` (`visit_id`),
  KEY `fk_cct_appt` (`appointment_id`),
  KEY `fk_cct_presc` (`prescription_id`),
  KEY `fk_cct_doctor` (`escalated_to_doctor_id`),
  CONSTRAINT `fk_cct_appt` FOREIGN KEY (`appointment_id`) REFERENCES `appointments` (`appointment_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_cct_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_cct_doctor` FOREIGN KEY (`escalated_to_doctor_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_cct_presc` FOREIGN KEY (`prescription_id`) REFERENCES `prescriptions` (`prescription_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_cct_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_cct_staff` FOREIGN KEY (`assigned_staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_cct_visit` FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=85 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Công việc chăm sóc khách hàng';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `customer_care_tasks`
--

LOCK TABLES `customer_care_tasks` WRITE;
/*!40000 ALTER TABLE `customer_care_tasks` DISABLE KEYS */;
INSERT INTO `customer_care_tasks` VALUES (1,'CSKH2018778',1,1,'APPOINTMENT_REMINDER',1,1,NULL,NULL,NULL,NULL,'2026-10-30','CANCELLED','Nhắc lịch hẹn tái khám ngày 31/10/2026: Tái khám kiểm tra sau điều trị | Ghi chú thêm: Được tạo từ ca khám #1',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(2,'NS1A24512C760C4DB5',3,1,'NO_SHOW_RECALL',NULL,2,NULL,NULL,NULL,NULL,'2026-10-28','PENDING','Liên hệ bệnh nhân không đến theo lịch LHFT0701',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(3,'NSA15B5D30DD574027',10,1,'NO_SHOW_RECALL',NULL,7,NULL,NULL,NULL,NULL,'2026-10-28','PENDING','Liên hệ bệnh nhân không đến theo lịch LHFT0708',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(4,'NS7ED3109758404D94',13,2,'NO_SHOW_RECALL',NULL,9,NULL,NULL,NULL,NULL,'2026-10-28','PENDING','Liên hệ bệnh nhân không đến theo lịch LHFT0711',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(5,'NS37E17C1376614ECE',9,1,'NO_SHOW_RECALL',NULL,6,NULL,NULL,NULL,NULL,'2026-10-29','PENDING','Liên hệ bệnh nhân không đến theo lịch LHFT0707',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(6,'NSC776020C719D4496',1,1,'NO_SHOW_RECALL',NULL,1,NULL,NULL,NULL,NULL,'2026-10-31','PENDING','Liên hệ bệnh nhân không đến theo lịch TK261031-6777',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(7,'NS3309CEE298F343CE',15,1,'NO_SHOW_RECALL',NULL,22,NULL,NULL,NULL,NULL,'2026-11-08','PENDING','Liên hệ bệnh nhân không đến theo lịch TESTd55bf20bdb7811f1',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(8,'NS480CCE8EBB794B43',14,1,'NO_SHOW_RECALL',NULL,24,NULL,NULL,NULL,NULL,'2026-11-08','PENDING','Liên hệ bệnh nhân không đến theo lịch LHE43276EF7D524E93',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(9,'CSKH-SEED-01',16,1,'POST_TREATMENT_FOLLOWUP',23,27,NULL,11,NULL,NULL,'2026-11-12','IN_PROGRESS','Gọi hỏi thăm tình trạng cầm máu & giảm sưng sau nhổ răng khôn R48',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(10,'NSF272DB1EA7B648CC',17,2,'NO_SHOW_RECALL',NULL,28,NULL,NULL,NULL,NULL,'2026-11-12','PENDING','Liên hệ bệnh nhân không đến theo lịch LH-SEED-02',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(11,'NSCE978FA20EF842B0',14,1,'NO_SHOW_RECALL',NULL,35,NULL,NULL,NULL,NULL,'2026-11-13','PENDING','Liên hệ bệnh nhân không đến theo lịch LHB248034A323F43D3',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(12,'NS7ACE2531B9D64282',2,498,'NO_SHOW_RECALL',NULL,38,NULL,NULL,NULL,NULL,'2026-11-13','PENDING','Liên hệ bệnh nhân không đến theo lịch LHE54C7E520F734795',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(13,'NS6304C6E70EA344A1',14,498,'NO_SHOW_RECALL',NULL,39,NULL,NULL,NULL,NULL,'2026-11-13','PENDING','Liên hệ bệnh nhân không đến theo lịch LH170F57F0EC2B4495',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(14,'NS446CD55B4E724906',14,1,'NO_SHOW_RECALL',NULL,40,NULL,NULL,NULL,NULL,'2026-11-13','PENDING','Liên hệ bệnh nhân không đến theo lịch LH75CB4FDD297B4F6B',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(15,'NS051D6268348B433E',15,1,'NO_SHOW_RECALL',NULL,41,NULL,NULL,NULL,NULL,'2026-11-13','PENDING','Liên hệ bệnh nhân không đến theo lịch LH9C4A8778B8ED4045',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(16,'TASK36445338',18,2,'APPOINTMENT_REMINDER',NULL,29,NULL,13,NULL,NULL,'2026-11-11','PENDING','Nhắc lịch hẹn khám mã LH-SEED-03 ngày 2026-11-12 (Lấy cao răng & Đánh bóng siêu âm)',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(17,'TASK36445339',14,1,'POST_TREATMENT_FOLLOWUP',22,NULL,NULL,2,NULL,NULL,'2026-11-14','PENDING','Hỏi thăm sức khỏe bệnh nhân sau ca khám V8A3F25AAE8FB4CB0 (lươt 2)',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(18,'TASK36445340',14,1,'POST_TREATMENT_FOLLOWUP',21,NULL,NULL,2,NULL,NULL,'2026-11-14','PENDING','Hỏi thăm sức khỏe bệnh nhân sau ca khám V890BCB349F324BC4 (1)',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(19,'TASK36445341',1,1,'POST_TREATMENT_FOLLOWUP',19,NULL,NULL,2,NULL,NULL,'2026-11-14','PENDING','Hỏi thăm sức khỏe bệnh nhân sau ca khám VD58FE3BA98314DCC (Dữ liệu test: khám răng để kiểm tra luồng lập hóa đơn)',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(20,'TASK36445342',2,1,'POST_TREATMENT_FOLLOWUP',17,NULL,NULL,2,NULL,NULL,'2026-11-14','PENDING','Hỏi thăm sức khỏe bệnh nhân sau ca khám VCB2FA649C2EA4CE2 (test2)',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(21,'TASK36445343',15,1,'POST_TREATMENT_FOLLOWUP',16,NULL,NULL,2,NULL,NULL,'2026-11-14','PENDING','Hỏi thăm sức khỏe bệnh nhân sau ca khám V45FD012E3DDA4B81 (Dữ liệu test: khám răng để kiểm tra luồng lập hóa đơn, Đau nhức khi ăn nhai, Chảy máu chân răng, Khám định kỳ & Lấy cao răng, Tư vấn cấy ghép Implant, Ê buốt nóng lạnh)',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(22,'TASK36445344',15,1,'POST_TREATMENT_FOLLOWUP',15,NULL,NULL,2,NULL,NULL,'2026-11-14','PENDING','Hỏi thăm sức khỏe bệnh nhân sau ca khám VIS10007 (Khám và điều trị tại ghế theo yêu cầu)',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(23,'TASK36445345',2,1,'POST_TREATMENT_FOLLOWUP',9,NULL,NULL,2,NULL,NULL,'2026-11-14','PENDING','Hỏi thăm sức khỏe bệnh nhân sau ca khám VIS-FT21-DEMO-03',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(24,'TASK36445346',16,1,'MEDICATION_REMINDER',23,NULL,11,2,NULL,NULL,'2026-11-19','PENDING','Nhắc bệnh nhân dùng thuốc theo đơn TOA-SEED-01 — Chẩn đoán: [K01.1] Hậu phẫu nhổ răng khôn R48 — Lời dặn: Cắn gạc 45 phút, chườm lạnh 24h đầu, uống thuốc đúng liều.',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(25,'TASK36445347',14,1,'MEDICATION_REMINDER',22,NULL,10,2,NULL,NULL,'2026-11-16','PENDING','Nhắc bệnh nhân dùng thuốc theo đơn DT9115358 — Chẩn đoán: K01.1 - Răng khôn mọc kẹt / mọc ngầm — Lời dặn: Cắn chặt bông gòn trong 45-60 phút. Tuyệt đối không khạc nhổ, không mút chíp vết thương, không súc miệng nước muối trong 24 giờ đầu. Chườm đá lạnh ngoài má ngày đầu giảm sưng. Tái khám cắt chỉ sau 7 ngày.',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(26,'TASK36445348',14,1,'MEDICATION_REMINDER',21,NULL,9,2,NULL,NULL,'2026-11-22','PENDING','Nhắc bệnh nhân dùng thuốc theo đơn DT2282280 — Chẩn đoán: K01.1 - Răng khôn mọc kẹt / mọc ngầm — Lời dặn: Dùng chỉ tơ nha khoa sau mỗi bữa ăn. Chải răng đúng góc 45 độ dọc thân răng. Uống thuốc đều đặn đủ liệu trình.',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(27,'TASK36445349',1,1,'MEDICATION_REMINDER',19,NULL,8,2,NULL,NULL,'2026-11-22','PENDING','Nhắc bệnh nhân dùng thuốc theo đơn DT1241438 — Chẩn đoán: K02.1 - Sâu ngà răng — Lời dặn: Dùng chỉ tơ nha khoa sau mỗi bữa ăn. Chải răng đúng góc 45 độ dọc thân răng. Uống thuốc đều đặn đủ liệu trình.',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(28,'TASK36445350',15,1,'MEDICATION_REMINDER',16,NULL,7,2,NULL,NULL,'2026-11-11','PENDING','Nhắc bệnh nhân dùng thuốc theo đơn DT6690984 — Chẩn đoán: K04.1 - Hoại tử tủy răng — Lời dặn: Uống thuốc sau khi ăn no. Nghỉ ngơi hợp lý, tránh thức khuya. Nếu đau tăng hoặc có sốt cao cần liên hệ phòng khám ngay.',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(29,'TASK36445351',15,1,'MEDICATION_REMINDER',15,NULL,6,2,NULL,NULL,'2026-11-09','PENDING','Nhắc bệnh nhân dùng thuốc theo đơn DT2654558 — Chẩn đoán: K01.1 - Răng khôn mọc kẹt / mọc ngầm — Lời dặn: Cắn chặt bông gòn trong 45-60 phút. Tuyệt đối không khạc nhổ, không mút chíp vết thương, không súc miệng nước muối trong 24 giờ đầu. Chườm đá lạnh ngoài má ngày đầu giảm sưng. Tái khám cắt chỉ sau 7 ngày.',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(30,'TASK36445352',2,1,'MEDICATION_REMINDER',9,NULL,5,2,NULL,NULL,'2026-11-14','PENDING','Nhắc bệnh nhân dùng thuốc theo đơn DT8-FD583815 — Chẩn đoán: test thuốc — Lời dặn: test1',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(31,'TASK36445353',2,1,'MEDICATION_REMINDER',9,NULL,4,2,NULL,NULL,'2026-11-14','PENDING','Nhắc bệnh nhân dùng thuốc theo đơn DT8-FD583814 — Chẩn đoán: test — Lời dặn: thuoc test',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(32,'TASK36445354',2,1,'MEDICATION_REMINDER',9,NULL,2,2,NULL,NULL,'2026-11-14','PENDING','Nhắc bệnh nhân dùng thuốc theo đơn DT8-FD583721 — Chẩn đoán: Du lieu kiem thu phan mem — Lời dặn: note bac si',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(33,'TASK36445355',2,1,'MEDICATION_REMINDER',13,NULL,1,2,NULL,NULL,'2026-11-14','PENDING','Nhắc bệnh nhân dùng thuốc theo đơn DT8-FD550812 — Chẩn đoán: Du lieu kiem thu phan mem — Lời dặn: Thuoc gia lap, khong su dung dieu tri',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(34,'TASK36445356',15,1,'APPOINTMENT_REMINDER',NULL,17,NULL,2,NULL,NULL,'2026-11-01','PENDING','Nhắc lịch hẹn khám mã LH460872C904544AD9 ngày 2026-11-02 (cạo vôi răng1)',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(35,'TASK36445357',8,1,'NO_SHOW_RECALL',NULL,5,NULL,2,NULL,NULL,'2026-11-14','PENDING','Liên hệ đặt lại lịch cho bệnh nhân lỡ hẹn mã LHFT0706',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(36,'TASK36445358',4,1,'APPOINTMENT_REMINDER',NULL,3,NULL,2,NULL,NULL,'2026-10-27','PENDING','Nhắc lịch hẹn khám mã LHFT0702 ngày 2026-10-28',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(37,'TASK48980618',2,498,'APPOINTMENT_REMINDER',NULL,43,NULL,8,NULL,NULL,'2026-11-13','PENDING','Nhắc lịch hẹn khám mã LHC580E1806C164CE3 ngày 2026-11-14',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(38,'TASK48980619',14,1,'APPOINTMENT_REMINDER',NULL,44,NULL,2,NULL,NULL,'2026-11-13','PENDING','Nhắc lịch hẹn khám mã LHE355A30B20F64B0E ngày 2026-11-14',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(39,'TASK59881488',19,1,'MEDICATION_REMINDER',34,NULL,12,2,NULL,NULL,'2026-11-21','PENDING','Nhắc bệnh nhân dùng thuốc theo đơn DT412851 — Chẩn đoán: K02.1 - Sâu ngà răng',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(40,'TASK35558173',14,1,'POST_TREATMENT_FOLLOWUP',36,NULL,NULL,2,NULL,NULL,'2026-11-16','PENDING','Hỏi thăm sức khỏe bệnh nhân sau ca khám V736296F7AAE940AB (q)',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(41,'TASK40537997',18,498,'APPOINTMENT_REMINDER',NULL,45,NULL,8,NULL,NULL,'2026-11-19','PENDING','Nhắc lịch hẹn khám mã LH664918027CA641E0 ngày 2026-11-20',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(42,'TASK40537998',17,498,'APPOINTMENT_REMINDER',NULL,46,NULL,8,NULL,NULL,'2026-11-19','PENDING','Nhắc lịch hẹn khám mã LHBE32F02C5E5C4BD8 ngày 2026-11-20',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(43,'TASK52496792',5,1,'APPOINTMENT_REMINDER',NULL,47,NULL,2,NULL,NULL,'2026-11-19','PENDING','Nhắc lịch hẹn khám mã LH46A838FAFDD547F9 ngày 2026-11-20',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(44,'TASK52496793',9,1,'APPOINTMENT_REMINDER',NULL,48,NULL,2,NULL,NULL,'2026-11-19','PENDING','Nhắc lịch hẹn khám mã LH97B1C67C70CB4E42 ngày 2026-11-20',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(45,'TASK52496794',5,1,'POST_TREATMENT_FOLLOWUP',39,NULL,NULL,2,NULL,NULL,'2026-11-21','PENDING','Hỏi thăm sức khỏe bệnh nhân sau ca khám V69D175FA889E412E (3)',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(46,'TASK56827379',18,1,'APPOINTMENT_REMINDER',NULL,49,NULL,2,NULL,NULL,'2026-11-19','CANCELLED','Nhắc lịch hẹn khám mã LHB6CCD264F41E4D04 ngày 2026-11-20',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(47,'TASK56827380',6,1,'APPOINTMENT_REMINDER',NULL,50,NULL,2,NULL,NULL,'2026-11-19','PENDING','Nhắc lịch hẹn khám mã LH729F34735A4745BF ngày 2026-11-20',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(48,'TASK56827381',6,1,'APPOINTMENT_REMINDER',NULL,51,NULL,2,NULL,NULL,'2026-11-19','CANCELLED','Nhắc lịch hẹn khám mã LHB5A617E394414CE6 ngày 2026-11-20',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(49,'TASK56827382',14,1,'APPOINTMENT_REMINDER',NULL,53,NULL,2,NULL,NULL,'2026-11-19','CANCELLED','Nhắc lịch hẹn khám mã LHAEDC9A95CACC4E ngày 2026-11-20',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(50,'TASK56827383',14,1,'APPOINTMENT_REMINDER',NULL,52,NULL,2,NULL,NULL,'2026-11-19','CANCELLED','Nhắc lịch hẹn khám mã LHAF09BE386D2942 ngày 2026-11-20',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(51,'TASK57917265',1,1,'APPOINTMENT_REMINDER',NULL,54,NULL,2,NULL,NULL,'2026-11-19','PENDING','Nhắc lịch hẹn khám mã LHDABE28C1CCC94961 ngày 2026-11-20',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(52,'TASK57917266',4,1,'APPOINTMENT_REMINDER',NULL,55,NULL,2,NULL,NULL,'2026-11-19','PENDING','Nhắc lịch hẹn khám mã LHCC932DCBAB1E404A ngày 2026-11-20',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(53,'TASK57917267',2,1,'APPOINTMENT_REMINDER',NULL,56,NULL,2,NULL,NULL,'2026-11-19','PENDING','Nhắc lịch hẹn khám mã LH82BB3AD53DCD4FBD ngày 2026-11-20',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(54,'TASK57917268',9,1,'POST_TREATMENT_FOLLOWUP',40,NULL,NULL,2,NULL,NULL,'2026-11-21','PENDING','Hỏi thăm sức khỏe bệnh nhân sau ca khám VE85F53E175FE4AF3 (4)',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(55,'TASK57917269',19,1,'APPOINTMENT_REMINDER',NULL,57,NULL,2,NULL,NULL,'2026-11-19','PENDING','Nhắc lịch hẹn khám mã LH0991421404FC4E0B ngày 2026-11-20',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(56,'TASK92121812',18,1,'NO_SHOW_RECALL',NULL,49,NULL,2,NULL,NULL,'2026-11-20','PENDING','Liên hệ đặt lại lịch cho bệnh nhân lỡ hẹn mã LHB6CCD264F41E4D04',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(57,'TASK92121813',6,1,'NO_SHOW_RECALL',NULL,51,NULL,2,NULL,NULL,'2026-11-20','PENDING','Liên hệ đặt lại lịch cho bệnh nhân lỡ hẹn mã LHB5A617E394414CE6',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(58,'TASK92121814',14,1,'NO_SHOW_RECALL',NULL,52,NULL,2,NULL,NULL,'2026-11-20','PENDING','Liên hệ đặt lại lịch cho bệnh nhân lỡ hẹn mã LHAF09BE386D2942',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(59,'TASK92121815',14,1,'NO_SHOW_RECALL',NULL,53,NULL,2,NULL,NULL,'2026-11-20','PENDING','Liên hệ đặt lại lịch cho bệnh nhân lỡ hẹn mã LHAEDC9A95CACC4E',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(60,'TASK48715330',20,1,'APPOINTMENT_REMINDER',NULL,58,NULL,2,NULL,NULL,'2026-11-20','PENDING','Nhắc lịch hẹn khám mã LH79798DE9C8934215 ngày 2026-11-21',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(61,'TASK48715331',18,1,'APPOINTMENT_REMINDER',NULL,59,NULL,2,NULL,NULL,'2026-11-20','PENDING','Nhắc lịch hẹn khám mã LH39281ECBA0404367 ngày 2026-11-21',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(62,'TASK48715332',2,1,'APPOINTMENT_REMINDER',NULL,60,NULL,2,NULL,NULL,'2026-11-20','PENDING','Nhắc lịch hẹn khám mã LH5973EDBAC1A041C0 ngày 2026-11-21',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(63,'TASK60862049',20,1,'APPOINTMENT_REMINDER',NULL,61,NULL,2,NULL,NULL,'2026-11-21','PENDING','Nhắc lịch hẹn khám mã LH14CF47AD3C694138 ngày 2026-11-22',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(64,'TASK15760042',20,1,'APPOINTMENT_REMINDER',NULL,62,NULL,2,NULL,NULL,'2026-11-21','CANCELLED','Nhắc lịch hẹn khám mã LH8075C356D65E4D7D ngày 2026-11-22',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(65,'TASK21187671',22,1,'APPOINTMENT_REMINDER',NULL,63,NULL,2,NULL,NULL,'2026-11-21','CANCELLED','Nhắc lịch hẹn khám mã LH09EDD6CD4CA94B70 ngày 2026-11-22',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(66,'TASK21187672',16,1,'APPOINTMENT_REMINDER',NULL,64,NULL,2,NULL,NULL,'2026-11-21','PENDING','Nhắc lịch hẹn khám mã LH9164459F4327403F ngày 2026-11-22',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(67,'TASK38777703',22,1,'NO_SHOW_RECALL',NULL,63,NULL,2,NULL,NULL,'2026-11-22','PENDING','Liên hệ đặt lại lịch cho bệnh nhân lỡ hẹn mã LH09EDD6CD4CA94B70',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(68,'TASK38777704',20,1,'NO_SHOW_RECALL',NULL,62,NULL,2,NULL,NULL,'2026-11-23','PENDING','Liên hệ đặt lại lịch cho bệnh nhân lỡ hẹn mã LH8075C356D65E4D7D',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(69,'TASK20348070',4,1,'APPOINTMENT_REMINDER',NULL,65,NULL,2,NULL,NULL,'2026-11-24','PENDING','Nhắc lịch hẹn khám mã LHBFDE298AF8C54243 ngày 2026-11-25 (Nhổ răng vĩnh viễn)',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(70,'TASK20348071',6,1,'APPOINTMENT_REMINDER',NULL,66,NULL,2,NULL,NULL,'2026-11-24','PENDING','Nhắc lịch hẹn khám mã LH66299828D2B84FA4 ngày 2026-11-25 (chỉnh nha)',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(71,'TASK20348072',4,1,'POST_TREATMENT_FOLLOWUP',58,NULL,NULL,2,NULL,NULL,'2026-11-26','PENDING','Hỏi thăm sức khỏe bệnh nhân sau ca khám VE56DDB6702414CB7 (f)',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(72,'TASK64950384',30,1,'APPOINTMENT_REMINDER',NULL,67,NULL,2,NULL,NULL,'2026-11-25','PENDING','Nhắc lịch hẹn khám mã LH5D327E1A6AC74A2C ngày 2026-11-26',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(73,'TASK87640592',19,1,'PAYMENT_REMINDER',NULL,NULL,NULL,2,NULL,NULL,'2026-11-14','PENDING','Nhắc thanh toán đợt 1 (Đợt 1: Đóng ban đầu (Gắn mắc cài / Bắt đầu)) - KHDT KHDT60338425 | Hạn: 2026-11-14 | Còn thiếu đợt này: 10.000.000 đ.',NULL,NULL,NULL,11,'2026-11-27 20:55:01.972024',NULL,'OVERDUE'),(74,'TASK87640593',16,1,'PAYMENT_REMINDER',NULL,NULL,NULL,2,NULL,NULL,'2026-11-26','PENDING','Nhắc thanh toán đợt 1 (Đợt 1: Đóng ban đầu (Gắn mắc cài / Bắt đầu)) - KHDT KHDT31883810 | Hạn: 2026-11-26 | Còn thiếu đợt này: 5.000.000 đ.',NULL,NULL,NULL,18,'2026-11-27 20:55:02.020227',NULL,'OVERDUE'),(75,'TASK56732400',2,1,'APPOINTMENT_REMINDER',NULL,68,NULL,2,NULL,NULL,'2026-11-27','PENDING','Nhắc lịch hẹn khám mã LH9C468CAC23444082 ngày 2026-11-28 (Điều trị tủy răng 01 chân)',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(76,'TASK56732401',33,499,'POST_TREATMENT_FOLLOWUP',62,NULL,NULL,28,NULL,NULL,'2026-11-29','PENDING','Hỏi thăm sức khỏe bệnh nhân sau ca khám VIS10048 (Khám và điều trị tại ghế theo yêu cầu) — Ghi chú điều trị: Bệnh nhân hợp tác tốt, đã hoàn tất lấy cao răng và trám răng 46. Dặn tái khám sau 6 tháng.',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(77,'TASK56732402',34,499,'POST_TREATMENT_FOLLOWUP',64,NULL,NULL,28,NULL,NULL,'2026-11-29','PENDING','Hỏi thăm sức khỏe bệnh nhân sau ca khám VIS10050 (Khám và điều trị tại ghế theo yêu cầu) — Ghi chú điều trị: Đã trám thẩm mỹ răng 16, khớp cắn ổn định, không cộm.',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(78,'TASK56732403',35,499,'POST_TREATMENT_FOLLOWUP',65,NULL,NULL,28,NULL,NULL,'2026-11-29','PENDING','Hỏi thăm sức khỏe bệnh nhân sau ca khám VIS10051 (Khám và điều trị tại ghế theo yêu cầu) — Ghi chú điều trị: Đã vệ sinh cao răng toàn hàm, hướng dẫn vệ sinh răng miệng và dùng chỉ nha khoa.',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(79,'TASK56732404',36,499,'POST_TREATMENT_FOLLOWUP',66,NULL,NULL,28,NULL,NULL,'2026-11-29','PENDING','Hỏi thăm sức khỏe bệnh nhân sau ca khám VIS10052 (Khám và điều trị tại ghế theo yêu cầu) — Ghi chú điều trị: Hoàn tất điều trị nội nha răng 36 và trám phục hồi. Dặn theo dõi và hẹn kiểm tra sau 1 tuần.',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(80,'TASK56732405',37,499,'POST_TREATMENT_FOLLOWUP',63,NULL,NULL,28,NULL,NULL,'2026-11-29','PENDING','Hỏi thăm sức khỏe bệnh nhân sau ca khám VIS10049 (Khám và điều trị tại ghế theo yêu cầu) — Ghi chú điều trị: Điều trị tủy răng 25 hoàn tất, đã hàn phục hồi. Hẹn tái khám kiểm tra sau 2 tuần.',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(81,'TASK56732406',38,499,'APPOINTMENT_REMINDER',NULL,69,NULL,28,NULL,NULL,'2026-11-27','CANCELLED','Nhắc lịch hẹn khám mã LHEC4150811EF248CD ngày 2026-11-28',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(82,'TASK61342847',18,1,'APPOINTMENT_REMINDER',NULL,70,NULL,2,NULL,NULL,'2026-11-27','PENDING','Nhắc lịch hẹn khám mã LH31B48E41AB0946CE ngày 2026-11-28 (nhổ răng khôn)',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(83,'TASK61342848',37,1,'APPOINTMENT_REMINDER',NULL,71,NULL,2,NULL,NULL,'2026-11-27','PENDING','Nhắc lịch hẹn khám mã LHE1F76BB2A13F40A7 ngày 2026-11-28 (nhổ răng khôn)',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(84,'TASK78449577',43,498,'POST_TREATMENT_FOLLOWUP',NULL,NULL,NULL,3,NULL,NULL,'2026-11-28','COMPLETED','2dfsaf',NULL,NULL,NULL,NULL,NULL,NULL,NULL);
/*!40000 ALTER TABLE `customer_care_tasks` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `dental_chairs`
--

DROP TABLE IF EXISTS `dental_chairs`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dental_chairs` (
  `chair_id` bigint NOT NULL AUTO_INCREMENT,
  `branch_id` bigint NOT NULL,
  `room_id` bigint DEFAULT NULL,
  `chair_code` varchar(20) NOT NULL,
  `chair_name` varchar(50) NOT NULL,
  `status` varchar(20) NOT NULL,
  `turnover_duration_minutes` int DEFAULT NULL,
  `turnover_started_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`chair_id`),
  UNIQUE KEY `uk_chair` (`branch_id`,`chair_code`),
  KEY `fk_chair_room` (`room_id`),
  CONSTRAINT `fk_chair_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_chair_room` FOREIGN KEY (`room_id`) REFERENCES `rooms` (`room_id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=12 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `dental_chairs`
--

LOCK TABLES `dental_chairs` WRITE;
/*!40000 ALTER TABLE `dental_chairs` DISABLE KEYS */;
INSERT INTO `dental_chairs` VALUES (1,1,1,'G01','Ghế Khám Tổng Quát 01','AVAILABLE',NULL,NULL),(2,1,2,'G02','Ghế Tiểu Phẫu 02','AVAILABLE',NULL,NULL),(3,1,3,'G03','Ghế Chỉnh Nha 03','AVAILABLE',NULL,NULL),(4,2,5,'G201','Ghế Khám Đống Đa 01','AVAILABLE',NULL,NULL),(5,2,6,'G202','Ghế Điều Trị Đống Đa 02','AVAILABLE',NULL,NULL),(6,498,7,'G301','Ghế Khám Cầu Giấy 01','AVAILABLE',NULL,NULL),(8,499,8,'G101','ghe 1','AVAILABLE',NULL,NULL),(9,499,8,'G102','ghe 2','AVAILABLE',NULL,NULL),(10,499,9,'G103','ghe 3','AVAILABLE',NULL,NULL),(11,499,10,'G104','ghe 4','AVAILABLE',NULL,NULL);
/*!40000 ALTER TABLE `dental_chairs` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `doctor_cover_grants`
--

DROP TABLE IF EXISTS `doctor_cover_grants`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `doctor_cover_grants` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `expires_at` datetime(6) NOT NULL,
  `granted_at` datetime(6) NOT NULL,
  `reason` varchar(255) NOT NULL,
  `revoked_at` datetime(6) DEFAULT NULL,
  `covering_doctor_id` bigint NOT NULL,
  `granted_by_user_id` bigint NOT NULL,
  `visit_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKldrxl9ec2n7saa6uxqwx2wjfc` (`covering_doctor_id`),
  KEY `FKd8rylpx80cklqqpijcne6ykj1` (`granted_by_user_id`),
  KEY `FK8stk066u10h50ji3s0g8tu8rj` (`visit_id`),
  CONSTRAINT `FK8stk066u10h50ji3s0g8tu8rj` FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`),
  CONSTRAINT `FKd8rylpx80cklqqpijcne6ykj1` FOREIGN KEY (`granted_by_user_id`) REFERENCES `users` (`user_id`),
  CONSTRAINT `FKldrxl9ec2n7saa6uxqwx2wjfc` FOREIGN KEY (`covering_doctor_id`) REFERENCES `staff_profiles` (`staff_id`)
) ENGINE=InnoDB AUTO_INCREMENT=22 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `doctor_cover_grants`
--

LOCK TABLES `doctor_cover_grants` WRITE;
/*!40000 ALTER TABLE `doctor_cover_grants` DISABLE KEYS */;
INSERT INTO `doctor_cover_grants` VALUES (1,'2026-11-13 19:34:06.000000','2026-11-12 19:34:06.000000','Hỗ trợ khám trực thay ca buổi sáng',NULL,9,1,24),(2,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,18,1,53),(3,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,16,1,53),(4,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,8,1,53),(5,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,10,1,53),(6,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,9,1,53),(7,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,18,1,50),(8,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,16,1,50),(9,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,8,1,50),(10,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,10,1,50),(11,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,9,1,50),(12,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,17,1,51),(13,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,16,1,51),(14,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,8,1,51),(15,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,10,1,51),(16,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,9,1,51),(17,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,18,1,52),(18,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,16,1,52),(19,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,8,1,52),(20,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,10,1,52),(21,'2027-11-22 08:16:14.000000','2026-11-22 08:16:14.000000','Demo nhóm: mở quyền truy cập liên khoa cho 4 ca mẫu',NULL,9,1,52);
/*!40000 ALTER TABLE `doctor_cover_grants` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `doctor_room_assignments`
--

DROP TABLE IF EXISTS `doctor_room_assignments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `doctor_room_assignments` (
  `assignment_id` bigint NOT NULL AUTO_INCREMENT,
  `effective_from` date NOT NULL,
  `effective_to` date DEFAULT NULL,
  `is_primary` bit(1) NOT NULL,
  `status` enum('ACTIVE','ENDED','INACTIVE') NOT NULL,
  `branch_id` bigint NOT NULL,
  `room_id` bigint NOT NULL,
  `staff_id` bigint NOT NULL,
  PRIMARY KEY (`assignment_id`),
  KEY `idx_doc_room_branch_staff_status` (`branch_id`,`staff_id`,`status`),
  KEY `idx_doc_room_room_status` (`room_id`,`status`),
  KEY `FK6sgruho2dcv0dk95vnhhf2r4t` (`staff_id`),
  CONSTRAINT `FK6sgruho2dcv0dk95vnhhf2r4t` FOREIGN KEY (`staff_id`) REFERENCES `staff_profiles` (`staff_id`),
  CONSTRAINT `FKc9lih75spxd4g731w7udfu872` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`),
  CONSTRAINT `FKsfh625s1ot5ol8w347d06ynv7` FOREIGN KEY (`room_id`) REFERENCES `rooms` (`room_id`)
) ENGINE=InnoDB AUTO_INCREMENT=25 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `doctor_room_assignments`
--

LOCK TABLES `doctor_room_assignments` WRITE;
/*!40000 ALTER TABLE `doctor_room_assignments` DISABLE KEYS */;
INSERT INTO `doctor_room_assignments` VALUES (1,'2026-11-24',NULL,_binary '','ACTIVE',1,1,8),(2,'2026-11-24',NULL,_binary '','ACTIVE',1,1,9),(3,'2026-11-24',NULL,_binary '','ACTIVE',1,1,16),(4,'2026-11-24',NULL,_binary '','ACTIVE',1,1,17),(5,'2026-11-24',NULL,_binary '','ACTIVE',1,1,18),(6,'2026-11-24',NULL,_binary '','ACTIVE',1,2,8),(7,'2026-11-24',NULL,_binary '','ACTIVE',1,2,9),(8,'2026-11-24',NULL,_binary '','ACTIVE',1,2,16),(9,'2026-11-24',NULL,_binary '','ACTIVE',1,2,17),(10,'2026-11-24',NULL,_binary '','ACTIVE',1,2,18),(11,'2026-11-24',NULL,_binary '','ACTIVE',1,3,8),(12,'2026-11-24',NULL,_binary '','ACTIVE',1,3,9),(13,'2026-11-24',NULL,_binary '','ACTIVE',1,3,16),(14,'2026-11-24',NULL,_binary '','ACTIVE',1,3,17),(15,'2026-11-24',NULL,_binary '','ACTIVE',1,3,18),(20,'2026-11-28',NULL,_binary '\0','ACTIVE',499,8,24),(21,'2026-11-28',NULL,_binary '\0','INACTIVE',499,9,24),(22,'2026-11-28',NULL,_binary '\0','INACTIVE',499,10,24),(23,'2026-11-28',NULL,_binary '\0','ACTIVE',499,8,25),(24,'2026-11-28',NULL,_binary '\0','ACTIVE',499,9,26);
/*!40000 ALTER TABLE `doctor_room_assignments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `doctor_service_permissions`
--

DROP TABLE IF EXISTS `doctor_service_permissions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `doctor_service_permissions` (
  `permission_id` bigint NOT NULL AUTO_INCREMENT,
  `effective_from` date NOT NULL,
  `effective_to` date DEFAULT NULL,
  `note` varchar(255) DEFAULT NULL,
  `status` enum('ACTIVE','INACTIVE') NOT NULL,
  `branch_id` bigint DEFAULT NULL,
  `service_id` bigint NOT NULL,
  `staff_id` bigint NOT NULL,
  PRIMARY KEY (`permission_id`),
  KEY `idx_doc_svc_perm_lookup` (`service_id`,`status`,`branch_id`),
  KEY `FKagdq1vum0ijfy9s5gj9nt31kg` (`branch_id`),
  KEY `FKsn1dg3k8msht30koa54pmmnfg` (`staff_id`),
  CONSTRAINT `FK43f9gpk26g2786fhl7s2728hm` FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`),
  CONSTRAINT `FKagdq1vum0ijfy9s5gj9nt31kg` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`),
  CONSTRAINT `FKsn1dg3k8msht30koa54pmmnfg` FOREIGN KEY (`staff_id`) REFERENCES `staff_profiles` (`staff_id`)
) ENGINE=InnoDB AUTO_INCREMENT=679 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `doctor_service_permissions`
--

LOCK TABLES `doctor_service_permissions` WRITE;
/*!40000 ALTER TABLE `doctor_service_permissions` DISABLE KEYS */;
INSERT INTO `doctor_service_permissions` VALUES (1,'2026-11-24',NULL,'Seed test','ACTIVE',1,5,18),(2,'2026-11-24',NULL,'Seed test','ACTIVE',1,5,17),(3,'2026-11-24',NULL,'Seed test','ACTIVE',1,5,16),(4,'2026-11-24',NULL,'Seed test','ACTIVE',1,5,9),(5,'2026-11-24',NULL,'Seed test','ACTIVE',1,5,8),(6,'2026-11-24',NULL,'Seed test','ACTIVE',1,6,18),(7,'2026-11-24',NULL,'Seed test','ACTIVE',1,6,17),(8,'2026-11-24',NULL,'Seed test','ACTIVE',1,6,16),(9,'2026-11-24',NULL,'Seed test','ACTIVE',1,6,9),(10,'2026-11-24',NULL,'Seed test','ACTIVE',1,6,8),(11,'2026-11-24',NULL,'Seed test','ACTIVE',1,7,18),(12,'2026-11-24',NULL,'Seed test','ACTIVE',1,7,17),(13,'2026-11-24',NULL,'Seed test','ACTIVE',1,7,16),(14,'2026-11-24',NULL,'Seed test','ACTIVE',1,7,9),(15,'2026-11-24',NULL,'Seed test','ACTIVE',1,7,8),(16,'2026-11-24',NULL,'Seed test','ACTIVE',1,8,18),(17,'2026-11-24',NULL,'Seed test','ACTIVE',1,8,17),(18,'2026-11-24',NULL,'Seed test','ACTIVE',1,8,16),(19,'2026-11-24',NULL,'Seed test','ACTIVE',1,8,9),(20,'2026-11-24',NULL,'Seed test','ACTIVE',1,8,8),(21,'2026-11-24',NULL,'Seed test','ACTIVE',1,9,18),(22,'2026-11-24',NULL,'Seed test','ACTIVE',1,9,17),(23,'2026-11-24',NULL,'Seed test','ACTIVE',1,9,16),(24,'2026-11-24',NULL,'Seed test','ACTIVE',1,9,9),(25,'2026-11-24',NULL,'Seed test','ACTIVE',1,9,8),(26,'2026-11-24',NULL,'Seed test','ACTIVE',1,10,18),(27,'2026-11-24',NULL,'Seed test','ACTIVE',1,10,17),(28,'2026-11-24',NULL,'Seed test','ACTIVE',1,10,16),(29,'2026-11-24',NULL,'Seed test','ACTIVE',1,10,9),(30,'2026-11-24',NULL,'Seed test','ACTIVE',1,10,8),(31,'2026-11-24',NULL,'Seed test','ACTIVE',1,11,18),(32,'2026-11-24',NULL,'Seed test','ACTIVE',1,11,17),(33,'2026-11-24',NULL,'Seed test','ACTIVE',1,11,16),(34,'2026-11-24',NULL,'Seed test','ACTIVE',1,11,9),(35,'2026-11-24',NULL,'Seed test','ACTIVE',1,11,8),(36,'2026-11-24',NULL,'Seed test','ACTIVE',1,12,18),(37,'2026-11-24',NULL,'Seed test','ACTIVE',1,12,17),(38,'2026-11-24',NULL,'Seed test','ACTIVE',1,12,16),(39,'2026-11-24',NULL,'Seed test','ACTIVE',1,12,9),(40,'2026-11-24',NULL,'Seed test','ACTIVE',1,12,8),(41,'2026-11-24',NULL,'Seed test','ACTIVE',1,13,18),(42,'2026-11-24',NULL,'Seed test','ACTIVE',1,13,17),(43,'2026-11-24',NULL,'Seed test','ACTIVE',1,13,16),(44,'2026-11-24',NULL,'Seed test','ACTIVE',1,13,9),(45,'2026-11-24',NULL,'Seed test','ACTIVE',1,13,8),(46,'2026-11-24',NULL,'Seed test','ACTIVE',1,14,18),(47,'2026-11-24',NULL,'Seed test','ACTIVE',1,14,17),(48,'2026-11-24',NULL,'Seed test','ACTIVE',1,14,16),(49,'2026-11-24',NULL,'Seed test','ACTIVE',1,14,9),(50,'2026-11-24',NULL,'Seed test','ACTIVE',1,14,8),(51,'2026-11-24',NULL,'Seed test','ACTIVE',1,15,18),(52,'2026-11-24',NULL,'Seed test','ACTIVE',1,15,17),(53,'2026-11-24',NULL,'Seed test','ACTIVE',1,15,16),(54,'2026-11-24',NULL,'Seed test','ACTIVE',1,15,9),(55,'2026-11-24',NULL,'Seed test','ACTIVE',1,15,8),(56,'2026-11-24',NULL,'Seed test','ACTIVE',1,16,18),(57,'2026-11-24',NULL,'Seed test','ACTIVE',1,16,17),(58,'2026-11-24',NULL,'Seed test','ACTIVE',1,16,16),(59,'2026-11-24',NULL,'Seed test','ACTIVE',1,16,9),(60,'2026-11-24',NULL,'Seed test','ACTIVE',1,16,8),(61,'2026-11-24',NULL,'Seed test','ACTIVE',1,17,18),(62,'2026-11-24',NULL,'Seed test','ACTIVE',1,17,17),(63,'2026-11-24',NULL,'Seed test','ACTIVE',1,17,16),(64,'2026-11-24',NULL,'Seed test','ACTIVE',1,17,9),(65,'2026-11-24',NULL,'Seed test','ACTIVE',1,17,8),(66,'2026-11-24',NULL,'Seed test','ACTIVE',1,18,18),(67,'2026-11-24',NULL,'Seed test','ACTIVE',1,18,17),(68,'2026-11-24',NULL,'Seed test','ACTIVE',1,18,16),(69,'2026-11-24',NULL,'Seed test','ACTIVE',1,18,9),(70,'2026-11-24',NULL,'Seed test','ACTIVE',1,18,8),(71,'2026-11-24',NULL,'Seed test','ACTIVE',1,19,18),(72,'2026-11-24',NULL,'Seed test','ACTIVE',1,19,17),(73,'2026-11-24',NULL,'Seed test','ACTIVE',1,19,16),(74,'2026-11-24',NULL,'Seed test','ACTIVE',1,19,9),(75,'2026-11-24',NULL,'Seed test','ACTIVE',1,19,8),(76,'2026-11-24',NULL,'Seed test','ACTIVE',1,20,18),(77,'2026-11-24',NULL,'Seed test','ACTIVE',1,20,17),(78,'2026-11-24',NULL,'Seed test','ACTIVE',1,20,16),(79,'2026-11-24',NULL,'Seed test','ACTIVE',1,20,9),(80,'2026-11-24',NULL,'Seed test','ACTIVE',1,20,8),(81,'2026-11-24',NULL,'Seed test','ACTIVE',1,21,18),(82,'2026-11-24',NULL,'Seed test','ACTIVE',1,21,17),(83,'2026-11-24',NULL,'Seed test','ACTIVE',1,21,16),(84,'2026-11-24',NULL,'Seed test','ACTIVE',1,21,9),(85,'2026-11-24',NULL,'Seed test','ACTIVE',1,21,8),(86,'2026-11-24',NULL,'Seed test','ACTIVE',1,29,18),(87,'2026-11-24',NULL,'Seed test','ACTIVE',1,29,17),(88,'2026-11-24',NULL,'Seed test','ACTIVE',1,29,16),(89,'2026-11-24',NULL,'Seed test','ACTIVE',1,29,9),(90,'2026-11-24',NULL,'Seed test','ACTIVE',1,29,8),(91,'2026-11-24',NULL,'Seed test','ACTIVE',1,30,18),(92,'2026-11-24',NULL,'Seed test','ACTIVE',1,30,17),(93,'2026-11-24',NULL,'Seed test','ACTIVE',1,30,16),(94,'2026-11-24',NULL,'Seed test','ACTIVE',1,30,9),(95,'2026-11-24',NULL,'Seed test','ACTIVE',1,30,8),(96,'2026-11-24',NULL,'Seed test','ACTIVE',1,31,18),(97,'2026-11-24',NULL,'Seed test','ACTIVE',1,31,17),(98,'2026-11-24',NULL,'Seed test','ACTIVE',1,31,16),(99,'2026-11-24',NULL,'Seed test','ACTIVE',1,31,9),(100,'2026-11-24',NULL,'Seed test','ACTIVE',1,31,8),(101,'2026-11-24',NULL,'Seed test','ACTIVE',1,32,18),(102,'2026-11-24',NULL,'Seed test','ACTIVE',1,32,17),(103,'2026-11-24',NULL,'Seed test','ACTIVE',1,32,16),(104,'2026-11-24',NULL,'Seed test','ACTIVE',1,32,9),(105,'2026-11-24',NULL,'Seed test','ACTIVE',1,32,8),(106,'2026-11-24',NULL,'Seed test','ACTIVE',1,33,18),(107,'2026-11-24',NULL,'Seed test','ACTIVE',1,33,17),(108,'2026-11-24',NULL,'Seed test','ACTIVE',1,33,16),(109,'2026-11-24',NULL,'Seed test','ACTIVE',1,33,9),(110,'2026-11-24',NULL,'Seed test','ACTIVE',1,33,8),(111,'2026-11-24',NULL,'Seed test','ACTIVE',1,34,18),(112,'2026-11-24',NULL,'Seed test','ACTIVE',1,34,17),(113,'2026-11-24',NULL,'Seed test','ACTIVE',1,34,16),(114,'2026-11-24',NULL,'Seed test','ACTIVE',1,34,9),(115,'2026-11-24',NULL,'Seed test','ACTIVE',1,34,8),(116,'2026-11-24',NULL,'Seed test','ACTIVE',1,35,18),(117,'2026-11-24',NULL,'Seed test','ACTIVE',1,35,17),(118,'2026-11-24',NULL,'Seed test','ACTIVE',1,35,16),(119,'2026-11-24',NULL,'Seed test','ACTIVE',1,35,9),(120,'2026-11-24',NULL,'Seed test','ACTIVE',1,35,8),(121,'2026-11-24',NULL,'Seed test','ACTIVE',1,36,18),(122,'2026-11-24',NULL,'Seed test','ACTIVE',1,36,17),(123,'2026-11-24',NULL,'Seed test','ACTIVE',1,36,16),(124,'2026-11-24',NULL,'Seed test','ACTIVE',1,36,9),(125,'2026-11-24',NULL,'Seed test','ACTIVE',1,36,8),(126,'2026-11-24',NULL,'Seed test','ACTIVE',1,37,18),(127,'2026-11-24',NULL,'Seed test','ACTIVE',1,37,17),(128,'2026-11-24',NULL,'Seed test','ACTIVE',1,37,16),(129,'2026-11-24',NULL,'Seed test','ACTIVE',1,37,9),(130,'2026-11-24',NULL,'Seed test','ACTIVE',1,37,8),(131,'2026-11-24',NULL,'Seed test','ACTIVE',1,38,18),(132,'2026-11-24',NULL,'Seed test','ACTIVE',1,38,17),(133,'2026-11-24',NULL,'Seed test','ACTIVE',1,38,16),(134,'2026-11-24',NULL,'Seed test','ACTIVE',1,38,9),(135,'2026-11-24',NULL,'Seed test','ACTIVE',1,38,8),(136,'2026-11-24',NULL,'Seed test','ACTIVE',1,39,18),(137,'2026-11-24',NULL,'Seed test','ACTIVE',1,39,17),(138,'2026-11-24',NULL,'Seed test','ACTIVE',1,39,16),(139,'2026-11-24',NULL,'Seed test','ACTIVE',1,39,9),(140,'2026-11-24',NULL,'Seed test','ACTIVE',1,39,8),(141,'2026-11-24',NULL,'Seed test','ACTIVE',1,40,18),(142,'2026-11-24',NULL,'Seed test','ACTIVE',1,40,17),(143,'2026-11-24',NULL,'Seed test','ACTIVE',1,40,16),(144,'2026-11-24',NULL,'Seed test','ACTIVE',1,40,9),(145,'2026-11-24',NULL,'Seed test','ACTIVE',1,40,8),(146,'2026-11-24',NULL,'Seed test','ACTIVE',1,41,18),(147,'2026-11-24',NULL,'Seed test','ACTIVE',1,41,17),(148,'2026-11-24',NULL,'Seed test','ACTIVE',1,41,16),(149,'2026-11-24',NULL,'Seed test','ACTIVE',1,41,9),(150,'2026-11-24',NULL,'Seed test','ACTIVE',1,41,8),(151,'2026-11-24',NULL,'Seed test','ACTIVE',1,42,18),(152,'2026-11-24',NULL,'Seed test','ACTIVE',1,42,17),(153,'2026-11-24',NULL,'Seed test','ACTIVE',1,42,16),(154,'2026-11-24',NULL,'Seed test','ACTIVE',1,42,9),(155,'2026-11-24',NULL,'Seed test','ACTIVE',1,42,8),(156,'2026-11-24',NULL,'Seed test','ACTIVE',1,43,18),(157,'2026-11-24',NULL,'Seed test','ACTIVE',1,43,17),(158,'2026-11-24',NULL,'Seed test','ACTIVE',1,43,16),(159,'2026-11-24',NULL,'Seed test','ACTIVE',1,43,9),(160,'2026-11-24',NULL,'Seed test','ACTIVE',1,43,8),(161,'2026-11-24',NULL,'Seed test','ACTIVE',1,44,18),(162,'2026-11-24',NULL,'Seed test','ACTIVE',1,44,17),(163,'2026-11-24',NULL,'Seed test','ACTIVE',1,44,16),(164,'2026-11-24',NULL,'Seed test','ACTIVE',1,44,9),(165,'2026-11-24',NULL,'Seed test','ACTIVE',1,44,8),(166,'2026-11-24',NULL,'Seed test','ACTIVE',1,45,18),(167,'2026-11-24',NULL,'Seed test','ACTIVE',1,45,17),(168,'2026-11-24',NULL,'Seed test','ACTIVE',1,45,16),(169,'2026-11-24',NULL,'Seed test','ACTIVE',1,45,9),(170,'2026-11-24',NULL,'Seed test','ACTIVE',1,45,8),(171,'2026-11-24',NULL,'Seed test','ACTIVE',1,46,18),(172,'2026-11-24',NULL,'Seed test','ACTIVE',1,46,17),(173,'2026-11-24',NULL,'Seed test','ACTIVE',1,46,16),(174,'2026-11-24',NULL,'Seed test','ACTIVE',1,46,9),(175,'2026-11-24',NULL,'Seed test','ACTIVE',1,46,8),(176,'2026-11-24',NULL,'Seed test','ACTIVE',1,47,18),(177,'2026-11-24',NULL,'Seed test','ACTIVE',1,47,17),(178,'2026-11-24',NULL,'Seed test','ACTIVE',1,47,16),(179,'2026-11-24',NULL,'Seed test','ACTIVE',1,47,9),(180,'2026-11-24',NULL,'Seed test','ACTIVE',1,47,8),(181,'2026-11-24',NULL,'Seed test','ACTIVE',1,48,18),(182,'2026-11-24',NULL,'Seed test','ACTIVE',1,48,17),(183,'2026-11-24',NULL,'Seed test','ACTIVE',1,48,16),(184,'2026-11-24',NULL,'Seed test','ACTIVE',1,48,9),(185,'2026-11-24',NULL,'Seed test','ACTIVE',1,48,8),(186,'2026-11-24',NULL,'Seed test','ACTIVE',1,49,18),(187,'2026-11-24',NULL,'Seed test','ACTIVE',1,49,17),(188,'2026-11-24',NULL,'Seed test','ACTIVE',1,49,16),(189,'2026-11-24',NULL,'Seed test','ACTIVE',1,49,9),(190,'2026-11-24',NULL,'Seed test','ACTIVE',1,49,8),(191,'2026-11-24',NULL,'Seed test','ACTIVE',1,50,18),(192,'2026-11-24',NULL,'Seed test','ACTIVE',1,50,17),(193,'2026-11-24',NULL,'Seed test','ACTIVE',1,50,16),(194,'2026-11-24',NULL,'Seed test','ACTIVE',1,50,9),(195,'2026-11-24',NULL,'Seed test','ACTIVE',1,50,8),(196,'2026-11-24',NULL,'Seed test','ACTIVE',1,51,18),(197,'2026-11-24',NULL,'Seed test','ACTIVE',1,51,17),(198,'2026-11-24',NULL,'Seed test','ACTIVE',1,51,16),(199,'2026-11-24',NULL,'Seed test','ACTIVE',1,51,9),(200,'2026-11-24',NULL,'Seed test','ACTIVE',1,51,8),(201,'2026-11-24',NULL,'Seed test','ACTIVE',1,52,18),(202,'2026-11-24',NULL,'Seed test','ACTIVE',1,52,17),(203,'2026-11-24',NULL,'Seed test','ACTIVE',1,52,16),(204,'2026-11-24',NULL,'Seed test','ACTIVE',1,52,9),(205,'2026-11-24',NULL,'Seed test','ACTIVE',1,52,8),(206,'2026-11-24',NULL,'Seed test','ACTIVE',1,53,18),(207,'2026-11-24',NULL,'Seed test','ACTIVE',1,53,17),(208,'2026-11-24',NULL,'Seed test','ACTIVE',1,53,16),(209,'2026-11-24',NULL,'Seed test','ACTIVE',1,53,9),(210,'2026-11-24',NULL,'Seed test','ACTIVE',1,53,8),(211,'2026-11-24',NULL,'Seed test','ACTIVE',1,54,18),(212,'2026-11-24',NULL,'Seed test','ACTIVE',1,54,17),(213,'2026-11-24',NULL,'Seed test','ACTIVE',1,54,16),(214,'2026-11-24',NULL,'Seed test','ACTIVE',1,54,9),(215,'2026-11-24',NULL,'Seed test','ACTIVE',1,54,8),(216,'2026-11-24',NULL,'Seed test','ACTIVE',1,55,18),(217,'2026-11-24',NULL,'Seed test','ACTIVE',1,55,17),(218,'2026-11-24',NULL,'Seed test','ACTIVE',1,55,16),(219,'2026-11-24',NULL,'Seed test','ACTIVE',1,55,9),(220,'2026-11-24',NULL,'Seed test','ACTIVE',1,55,8),(221,'2026-11-24',NULL,'Seed test','ACTIVE',1,56,18),(222,'2026-11-24',NULL,'Seed test','ACTIVE',1,56,17),(223,'2026-11-24',NULL,'Seed test','ACTIVE',1,56,16),(224,'2026-11-24',NULL,'Seed test','ACTIVE',1,56,9),(225,'2026-11-24',NULL,'Seed test','ACTIVE',1,56,8),(226,'2026-11-24',NULL,'Seed test','ACTIVE',1,57,18),(227,'2026-11-24',NULL,'Seed test','ACTIVE',1,57,17),(228,'2026-11-24',NULL,'Seed test','ACTIVE',1,57,16),(229,'2026-11-24',NULL,'Seed test','ACTIVE',1,57,9),(230,'2026-11-24',NULL,'Seed test','ACTIVE',1,57,8),(231,'2026-11-24',NULL,'Seed test','ACTIVE',1,58,18),(232,'2026-11-24',NULL,'Seed test','ACTIVE',1,58,17),(233,'2026-11-24',NULL,'Seed test','ACTIVE',1,58,16),(234,'2026-11-24',NULL,'Seed test','ACTIVE',1,58,9),(235,'2026-11-24',NULL,'Seed test','ACTIVE',1,58,8),(236,'2026-11-24',NULL,'Seed test','ACTIVE',1,59,18),(237,'2026-11-24',NULL,'Seed test','ACTIVE',1,59,17),(238,'2026-11-24',NULL,'Seed test','ACTIVE',1,59,16),(239,'2026-11-24',NULL,'Seed test','ACTIVE',1,59,9),(240,'2026-11-24',NULL,'Seed test','ACTIVE',1,59,8),(241,'2026-11-24',NULL,'Seed test','ACTIVE',1,60,18),(242,'2026-11-24',NULL,'Seed test','ACTIVE',1,60,17),(243,'2026-11-24',NULL,'Seed test','ACTIVE',1,60,16),(244,'2026-11-24',NULL,'Seed test','ACTIVE',1,60,9),(245,'2026-11-24',NULL,'Seed test','ACTIVE',1,60,8),(246,'2026-11-24',NULL,'Seed test','ACTIVE',1,61,18),(247,'2026-11-24',NULL,'Seed test','ACTIVE',1,61,17),(248,'2026-11-24',NULL,'Seed test','ACTIVE',1,61,16),(249,'2026-11-24',NULL,'Seed test','ACTIVE',1,61,9),(250,'2026-11-24',NULL,'Seed test','ACTIVE',1,61,8),(251,'2026-11-24',NULL,'Seed test','ACTIVE',1,62,18),(252,'2026-11-24',NULL,'Seed test','ACTIVE',1,62,17),(253,'2026-11-24',NULL,'Seed test','ACTIVE',1,62,16),(254,'2026-11-24',NULL,'Seed test','ACTIVE',1,62,9),(255,'2026-11-24',NULL,'Seed test','ACTIVE',1,62,8),(256,'2026-11-24',NULL,'Seed test','ACTIVE',1,63,18),(257,'2026-11-24',NULL,'Seed test','ACTIVE',1,63,17),(258,'2026-11-24',NULL,'Seed test','ACTIVE',1,63,16),(259,'2026-11-24',NULL,'Seed test','ACTIVE',1,63,9),(260,'2026-11-24',NULL,'Seed test','ACTIVE',1,63,8),(261,'2026-11-24',NULL,'Seed test','ACTIVE',1,64,18),(262,'2026-11-24',NULL,'Seed test','ACTIVE',1,64,17),(263,'2026-11-24',NULL,'Seed test','ACTIVE',1,64,16),(264,'2026-11-24',NULL,'Seed test','ACTIVE',1,64,9),(265,'2026-11-24',NULL,'Seed test','ACTIVE',1,64,8),(266,'2026-11-24',NULL,'Seed test','ACTIVE',1,65,18),(267,'2026-11-24',NULL,'Seed test','ACTIVE',1,65,17),(268,'2026-11-24',NULL,'Seed test','ACTIVE',1,65,16),(269,'2026-11-24',NULL,'Seed test','ACTIVE',1,65,9),(270,'2026-11-24',NULL,'Seed test','ACTIVE',1,65,8),(271,'2026-11-24',NULL,'Seed test','ACTIVE',1,66,18),(272,'2026-11-24',NULL,'Seed test','ACTIVE',1,66,17),(273,'2026-11-24',NULL,'Seed test','ACTIVE',1,66,16),(274,'2026-11-24',NULL,'Seed test','ACTIVE',1,66,9),(275,'2026-11-24',NULL,'Seed test','ACTIVE',1,66,8),(276,'2026-11-24',NULL,'Seed test','ACTIVE',1,67,18),(277,'2026-11-24',NULL,'Seed test','ACTIVE',1,67,17),(278,'2026-11-24',NULL,'Seed test','ACTIVE',1,67,16),(279,'2026-11-24',NULL,'Seed test','ACTIVE',1,67,9),(280,'2026-11-24',NULL,'Seed test','ACTIVE',1,67,8),(281,'2026-11-24',NULL,'Seed test','ACTIVE',1,68,18),(282,'2026-11-24',NULL,'Seed test','ACTIVE',1,68,17),(283,'2026-11-24',NULL,'Seed test','ACTIVE',1,68,16),(284,'2026-11-24',NULL,'Seed test','ACTIVE',1,68,9),(285,'2026-11-24',NULL,'Seed test','ACTIVE',1,68,8),(286,'2026-11-24',NULL,'Seed test','ACTIVE',1,69,18),(287,'2026-11-24',NULL,'Seed test','ACTIVE',1,69,17),(288,'2026-11-24',NULL,'Seed test','ACTIVE',1,69,16),(289,'2026-11-24',NULL,'Seed test','ACTIVE',1,69,9),(290,'2026-11-24',NULL,'Seed test','ACTIVE',1,69,8),(291,'2026-11-24',NULL,'Seed test','ACTIVE',1,70,18),(292,'2026-11-24',NULL,'Seed test','ACTIVE',1,70,17),(293,'2026-11-24',NULL,'Seed test','ACTIVE',1,70,16),(294,'2026-11-24',NULL,'Seed test','ACTIVE',1,70,9),(295,'2026-11-24',NULL,'Seed test','ACTIVE',1,70,8),(296,'2026-11-24',NULL,'Seed test','ACTIVE',1,71,18),(297,'2026-11-24',NULL,'Seed test','ACTIVE',1,71,17),(298,'2026-11-24',NULL,'Seed test','ACTIVE',1,71,16),(299,'2026-11-24',NULL,'Seed test','ACTIVE',1,71,9),(300,'2026-11-24',NULL,'Seed test','ACTIVE',1,71,8),(301,'2026-11-24',NULL,'Seed test','ACTIVE',1,72,18),(302,'2026-11-24',NULL,'Seed test','ACTIVE',1,72,17),(303,'2026-11-24',NULL,'Seed test','ACTIVE',1,72,16),(304,'2026-11-24',NULL,'Seed test','ACTIVE',1,72,9),(305,'2026-11-24',NULL,'Seed test','ACTIVE',1,72,8),(306,'2026-11-24',NULL,'Seed test','ACTIVE',1,73,18),(307,'2026-11-24',NULL,'Seed test','ACTIVE',1,73,17),(308,'2026-11-24',NULL,'Seed test','ACTIVE',1,73,16),(309,'2026-11-24',NULL,'Seed test','ACTIVE',1,73,9),(310,'2026-11-24',NULL,'Seed test','ACTIVE',1,73,8),(311,'2026-11-24',NULL,'Seed test','ACTIVE',1,74,18),(312,'2026-11-24',NULL,'Seed test','ACTIVE',1,74,17),(313,'2026-11-24',NULL,'Seed test','ACTIVE',1,74,16),(314,'2026-11-24',NULL,'Seed test','ACTIVE',1,74,9),(315,'2026-11-24',NULL,'Seed test','ACTIVE',1,74,8),(316,'2026-11-24',NULL,'Seed test','ACTIVE',1,75,18),(317,'2026-11-24',NULL,'Seed test','ACTIVE',1,75,17),(318,'2026-11-24',NULL,'Seed test','ACTIVE',1,75,16),(319,'2026-11-24',NULL,'Seed test','ACTIVE',1,75,9),(320,'2026-11-24',NULL,'Seed test','ACTIVE',1,75,8),(321,'2026-11-24',NULL,'Seed test','ACTIVE',1,76,18),(322,'2026-11-24',NULL,'Seed test','ACTIVE',1,76,17),(323,'2026-11-24',NULL,'Seed test','ACTIVE',1,76,16),(324,'2026-11-24',NULL,'Seed test','ACTIVE',1,76,9),(325,'2026-11-24',NULL,'Seed test','ACTIVE',1,76,8),(326,'2026-11-24',NULL,'Seed test','ACTIVE',1,77,18),(327,'2026-11-24',NULL,'Seed test','ACTIVE',1,77,17),(328,'2026-11-24',NULL,'Seed test','ACTIVE',1,77,16),(329,'2026-11-24',NULL,'Seed test','ACTIVE',1,77,9),(330,'2026-11-24',NULL,'Seed test','ACTIVE',1,77,8),(331,'2026-11-24',NULL,'Seed test','ACTIVE',1,78,18),(332,'2026-11-24',NULL,'Seed test','ACTIVE',1,78,17),(333,'2026-11-24',NULL,'Seed test','ACTIVE',1,78,16),(334,'2026-11-24',NULL,'Seed test','ACTIVE',1,78,9),(335,'2026-11-24',NULL,'Seed test','ACTIVE',1,78,8),(336,'2026-11-24',NULL,'Seed test','ACTIVE',1,79,18),(337,'2026-11-24',NULL,'Seed test','ACTIVE',1,79,17),(338,'2026-11-24',NULL,'Seed test','ACTIVE',1,79,16),(339,'2026-11-24',NULL,'Seed test','ACTIVE',1,79,9),(340,'2026-11-24',NULL,'Seed test','ACTIVE',1,79,8),(341,'2026-11-24',NULL,'Seed test','ACTIVE',1,80,18),(342,'2026-11-24',NULL,'Seed test','ACTIVE',1,80,17),(343,'2026-11-24',NULL,'Seed test','ACTIVE',1,80,16),(344,'2026-11-24',NULL,'Seed test','ACTIVE',1,80,9),(345,'2026-11-24',NULL,'Seed test','ACTIVE',1,80,8),(346,'2026-11-24',NULL,'Seed test','ACTIVE',1,81,18),(347,'2026-11-24',NULL,'Seed test','ACTIVE',1,81,17),(348,'2026-11-24',NULL,'Seed test','ACTIVE',1,81,16),(349,'2026-11-24',NULL,'Seed test','ACTIVE',1,81,9),(350,'2026-11-24',NULL,'Seed test','ACTIVE',1,81,8),(351,'2026-11-24',NULL,'Seed test','ACTIVE',1,82,18),(352,'2026-11-24',NULL,'Seed test','ACTIVE',1,82,17),(353,'2026-11-24',NULL,'Seed test','ACTIVE',1,82,16),(354,'2026-11-24',NULL,'Seed test','ACTIVE',1,82,9),(355,'2026-11-24',NULL,'Seed test','ACTIVE',1,82,8),(356,'2026-11-24',NULL,'Seed test','ACTIVE',1,83,18),(357,'2026-11-24',NULL,'Seed test','ACTIVE',1,83,17),(358,'2026-11-24',NULL,'Seed test','ACTIVE',1,83,16),(359,'2026-11-24',NULL,'Seed test','ACTIVE',1,83,9),(360,'2026-11-24',NULL,'Seed test','ACTIVE',1,83,8),(361,'2026-11-24',NULL,'Seed test','ACTIVE',1,84,18),(362,'2026-11-24',NULL,'Seed test','ACTIVE',1,84,17),(363,'2026-11-24',NULL,'Seed test','ACTIVE',1,84,16),(364,'2026-11-24',NULL,'Seed test','ACTIVE',1,84,9),(365,'2026-11-24',NULL,'Seed test','ACTIVE',1,84,8),(523,'2026-11-28',NULL,NULL,'INACTIVE',NULL,12,24),(524,'2026-11-28',NULL,NULL,'ACTIVE',NULL,14,24),(525,'2026-11-28',NULL,NULL,'ACTIVE',NULL,32,24),(526,'2026-11-28',NULL,NULL,'ACTIVE',NULL,15,24),(527,'2026-11-28',NULL,NULL,'INACTIVE',NULL,30,24),(528,'2026-11-28',NULL,NULL,'INACTIVE',NULL,16,24),(529,'2026-11-28',NULL,NULL,'ACTIVE',NULL,36,24),(530,'2026-11-28',NULL,NULL,'ACTIVE',NULL,17,24),(531,'2026-11-28',NULL,NULL,'ACTIVE',NULL,35,24),(532,'2026-11-28',NULL,NULL,'ACTIVE',NULL,33,24),(533,'2026-11-28',NULL,NULL,'ACTIVE',NULL,18,24),(534,'2026-11-28',NULL,NULL,'ACTIVE',NULL,34,24),(535,'2026-11-28',NULL,NULL,'ACTIVE',NULL,59,24),(536,'2026-11-28',NULL,NULL,'ACTIVE',NULL,31,24),(537,'2026-11-28',NULL,NULL,'ACTIVE',NULL,56,24),(538,'2026-11-28',NULL,NULL,'ACTIVE',NULL,58,24),(539,'2026-11-28',NULL,NULL,'ACTIVE',NULL,55,24),(540,'2026-11-28',NULL,NULL,'ACTIVE',NULL,54,24),(541,'2026-11-28',NULL,NULL,'ACTIVE',NULL,52,24),(542,'2026-11-28',NULL,NULL,'ACTIVE',NULL,53,24),(543,'2026-11-28',NULL,NULL,'ACTIVE',NULL,57,24),(544,'2026-11-28',NULL,NULL,'ACTIVE',NULL,19,24),(545,'2026-11-28',NULL,NULL,'ACTIVE',NULL,20,24),(546,'2026-11-28',NULL,NULL,'ACTIVE',NULL,80,24),(547,'2026-11-28',NULL,NULL,'ACTIVE',NULL,79,24),(548,'2026-11-28',NULL,NULL,'ACTIVE',NULL,77,24),(549,'2026-11-28',NULL,NULL,'ACTIVE',NULL,78,24),(550,'2026-11-28',NULL,NULL,'ACTIVE',NULL,84,24),(551,'2026-11-28',NULL,NULL,'ACTIVE',NULL,73,24),(552,'2026-11-28',NULL,NULL,'ACTIVE',NULL,71,24),(553,'2026-11-28',NULL,NULL,'ACTIVE',NULL,72,24),(554,'2026-11-28',NULL,NULL,'ACTIVE',NULL,63,24),(555,'2026-11-28',NULL,NULL,'ACTIVE',NULL,64,24),(556,'2026-11-28',NULL,NULL,'ACTIVE',NULL,69,24),(557,'2026-11-28',NULL,NULL,'ACTIVE',NULL,70,24),(558,'2026-11-28',NULL,NULL,'ACTIVE',NULL,67,24),(559,'2026-11-28',NULL,NULL,'ACTIVE',NULL,68,24),(560,'2026-11-28',NULL,NULL,'ACTIVE',NULL,65,24),(561,'2026-11-28',NULL,NULL,'ACTIVE',NULL,66,24),(562,'2026-11-28',NULL,NULL,'ACTIVE',NULL,81,24),(563,'2026-11-28',NULL,NULL,'ACTIVE',NULL,83,24),(564,'2026-11-28',NULL,NULL,'ACTIVE',NULL,82,24),(565,'2026-11-28',NULL,NULL,'ACTIVE',NULL,74,24),(566,'2026-11-28',NULL,NULL,'ACTIVE',NULL,75,24),(567,'2026-11-28',NULL,NULL,'ACTIVE',NULL,76,24),(568,'2026-11-28',NULL,NULL,'ACTIVE',NULL,29,24),(569,'2026-11-28',NULL,NULL,'ACTIVE',NULL,62,24),(570,'2026-11-28',NULL,NULL,'ACTIVE',NULL,21,24),(571,'2026-11-28',NULL,NULL,'ACTIVE',NULL,61,24),(572,'2026-11-28',NULL,NULL,'ACTIVE',NULL,60,24),(573,'2026-11-28',NULL,NULL,'INACTIVE',NULL,37,24),(574,'2026-11-28',NULL,NULL,'INACTIVE',NULL,38,24),(575,'2026-11-28',NULL,NULL,'INACTIVE',NULL,43,24),(576,'2026-11-28',NULL,NULL,'INACTIVE',NULL,45,24),(577,'2026-11-28',NULL,NULL,'INACTIVE',NULL,44,24),(578,'2026-11-28',NULL,NULL,'INACTIVE',NULL,42,24),(579,'2026-11-28',NULL,NULL,'INACTIVE',NULL,41,24),(580,'2026-11-28',NULL,NULL,'INACTIVE',NULL,40,24),(581,'2026-11-28',NULL,NULL,'INACTIVE',NULL,39,24),(582,'2026-11-28',NULL,NULL,'INACTIVE',NULL,46,24),(583,'2026-11-28',NULL,NULL,'INACTIVE',NULL,48,24),(584,'2026-11-28',NULL,NULL,'INACTIVE',NULL,47,24),(585,'2026-11-28',NULL,NULL,'INACTIVE',NULL,49,24),(586,'2026-11-28',NULL,NULL,'INACTIVE',NULL,51,24),(587,'2026-11-28',NULL,NULL,'INACTIVE',NULL,50,24),(588,'2026-11-28',NULL,NULL,'ACTIVE',NULL,11,24),(589,'2026-11-28',NULL,NULL,'ACTIVE',NULL,9,24),(590,'2026-11-28',NULL,NULL,'ACTIVE',NULL,8,24),(591,'2026-11-28',NULL,NULL,'ACTIVE',NULL,7,24),(592,'2026-11-28',NULL,NULL,'ACTIVE',NULL,10,24),(593,'2026-11-28',NULL,NULL,'INACTIVE',NULL,12,25),(594,'2026-11-28',NULL,NULL,'ACTIVE',NULL,14,25),(595,'2026-11-28',NULL,NULL,'ACTIVE',NULL,32,25),(596,'2026-11-28',NULL,NULL,'ACTIVE',NULL,15,25),(597,'2026-11-28',NULL,NULL,'INACTIVE',NULL,30,25),(598,'2026-11-28',NULL,NULL,'INACTIVE',NULL,16,25),(599,'2026-11-28',NULL,NULL,'INACTIVE',NULL,59,25),(600,'2026-11-28',NULL,NULL,'INACTIVE',NULL,31,25),(601,'2026-11-28',NULL,NULL,'INACTIVE',NULL,56,25),(602,'2026-11-28',NULL,NULL,'INACTIVE',NULL,58,25),(603,'2026-11-28',NULL,NULL,'INACTIVE',NULL,55,25),(604,'2026-11-28',NULL,NULL,'INACTIVE',NULL,54,25),(605,'2026-11-28',NULL,NULL,'INACTIVE',NULL,52,25),(606,'2026-11-28',NULL,NULL,'INACTIVE',NULL,53,25),(607,'2026-11-28',NULL,NULL,'INACTIVE',NULL,57,25),(608,'2026-11-28',NULL,NULL,'INACTIVE',NULL,19,25),(609,'2026-11-28',NULL,NULL,'INACTIVE',NULL,29,25),(610,'2026-11-28',NULL,NULL,'INACTIVE',NULL,62,25),(611,'2026-11-28',NULL,NULL,'INACTIVE',NULL,21,25),(612,'2026-11-28',NULL,NULL,'INACTIVE',NULL,61,25),(613,'2026-11-28',NULL,NULL,'INACTIVE',NULL,60,25),(614,'2026-11-28',NULL,NULL,'INACTIVE',NULL,11,25),(615,'2026-11-28',NULL,NULL,'INACTIVE',NULL,9,25),(616,'2026-11-28',NULL,NULL,'INACTIVE',NULL,8,25),(617,'2026-11-28',NULL,NULL,'INACTIVE',NULL,7,25),(618,'2026-11-28',NULL,NULL,'INACTIVE',NULL,10,25),(619,'2026-11-28',NULL,NULL,'INACTIVE',NULL,43,25),(620,'2026-11-28',NULL,NULL,'INACTIVE',NULL,45,25),(621,'2026-11-28',NULL,NULL,'INACTIVE',NULL,44,25),(622,'2026-11-28',NULL,NULL,'INACTIVE',NULL,42,25),(623,'2026-11-28',NULL,NULL,'INACTIVE',NULL,41,25),(624,'2026-11-28',NULL,NULL,'INACTIVE',NULL,40,25),(625,'2026-11-28',NULL,NULL,'INACTIVE',NULL,39,25),(626,'2026-11-28',NULL,NULL,'ACTIVE',NULL,36,26),(627,'2026-11-28',NULL,NULL,'ACTIVE',NULL,17,26),(628,'2026-11-28',NULL,NULL,'ACTIVE',NULL,35,26),(629,'2026-11-28',NULL,NULL,'ACTIVE',NULL,33,26),(630,'2026-11-28',NULL,NULL,'ACTIVE',NULL,18,26),(631,'2026-11-28',NULL,NULL,'ACTIVE',NULL,34,26),(632,'2026-11-28',NULL,NULL,'INACTIVE',NULL,20,26),(633,'2026-11-28',NULL,NULL,'INACTIVE',NULL,80,26),(634,'2026-11-28',NULL,NULL,'INACTIVE',NULL,79,26),(635,'2026-11-28',NULL,NULL,'INACTIVE',NULL,77,26),(636,'2026-11-28',NULL,NULL,'INACTIVE',NULL,78,26),(637,'2026-11-28',NULL,NULL,'INACTIVE',NULL,84,26),(638,'2026-11-28',NULL,NULL,'INACTIVE',NULL,73,26),(639,'2026-11-28',NULL,NULL,'INACTIVE',NULL,71,26),(640,'2026-11-28',NULL,NULL,'INACTIVE',NULL,72,26),(641,'2026-11-28',NULL,NULL,'INACTIVE',NULL,63,26),(642,'2026-11-28',NULL,NULL,'INACTIVE',NULL,64,26),(643,'2026-11-28',NULL,NULL,'INACTIVE',NULL,69,26),(644,'2026-11-28',NULL,NULL,'INACTIVE',NULL,70,26),(645,'2026-11-28',NULL,NULL,'INACTIVE',NULL,67,26),(646,'2026-11-28',NULL,NULL,'INACTIVE',NULL,68,26),(647,'2026-11-28',NULL,NULL,'INACTIVE',NULL,65,26),(648,'2026-11-28',NULL,NULL,'INACTIVE',NULL,66,26),(649,'2026-11-28',NULL,NULL,'INACTIVE',NULL,81,26),(650,'2026-11-28',NULL,NULL,'INACTIVE',NULL,83,26),(651,'2026-11-28',NULL,NULL,'INACTIVE',NULL,82,26),(652,'2026-11-28',NULL,NULL,'INACTIVE',NULL,74,26),(653,'2026-11-28',NULL,NULL,'INACTIVE',NULL,75,26),(654,'2026-11-28',NULL,NULL,'INACTIVE',NULL,76,26),(655,'2026-11-28',NULL,NULL,'INACTIVE',NULL,46,26),(656,'2026-11-28',NULL,NULL,'INACTIVE',NULL,48,26),(657,'2026-11-28',NULL,NULL,'INACTIVE',NULL,47,26),(658,'2026-11-28',NULL,NULL,'INACTIVE',NULL,49,26),(659,'2026-11-28',NULL,NULL,'INACTIVE',NULL,51,26),(660,'2026-11-28',NULL,NULL,'INACTIVE',NULL,50,26),(661,'2026-11-28',NULL,NULL,'ACTIVE',NULL,17,25),(662,'2026-11-28',NULL,NULL,'ACTIVE',NULL,18,25),(663,'2026-11-28',NULL,NULL,'ACTIVE',NULL,33,25),(664,'2026-11-28',NULL,NULL,'ACTIVE',NULL,34,25),(665,'2026-11-28',NULL,NULL,'ACTIVE',NULL,35,25),(666,'2026-11-28',NULL,NULL,'ACTIVE',NULL,36,25),(667,'2026-11-28',NULL,NULL,'ACTIVE',NULL,14,26),(668,'2026-11-28',NULL,NULL,'ACTIVE',NULL,15,26),(669,'2026-11-28',NULL,NULL,'ACTIVE',NULL,32,26),(670,'2026-11-28',NULL,NULL,'ACTIVE',NULL,14,27),(671,'2026-11-28',NULL,NULL,'ACTIVE',NULL,15,27),(672,'2026-11-28',NULL,NULL,'ACTIVE',NULL,17,27),(673,'2026-11-28',NULL,NULL,'ACTIVE',NULL,18,27),(674,'2026-11-28',NULL,NULL,'ACTIVE',NULL,32,27),(675,'2026-11-28',NULL,NULL,'ACTIVE',NULL,33,27),(676,'2026-11-28',NULL,NULL,'ACTIVE',NULL,34,27),(677,'2026-11-28',NULL,NULL,'ACTIVE',NULL,35,27),(678,'2026-11-28',NULL,NULL,'ACTIVE',NULL,36,27);
/*!40000 ALTER TABLE `doctor_service_permissions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `doctor_shift_assignments`
--

DROP TABLE IF EXISTS `doctor_shift_assignments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `doctor_shift_assignments` (
  `shift_assignment_id` bigint NOT NULL AUTO_INCREMENT,
  `active_slot_key` varchar(64) DEFAULT NULL,
  `assignment_role` enum('CO_ATTENDING','PRIMARY','REPLACEMENT') NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `note` varchar(500) DEFAULT NULL,
  `replacement_reason` varchar(500) DEFAULT NULL,
  `room_permission_overridden` bit(1) NOT NULL,
  `status` enum('ACTIVE','CANCELLED','ON_LEAVE','REPLACED') NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `work_date` date NOT NULL,
  `branch_id` bigint NOT NULL,
  `created_by` bigint DEFAULT NULL,
  `leave_request_id` bigint DEFAULT NULL,
  `replaced_by_user_id` bigint DEFAULT NULL,
  `replaced_for_staff_id` bigint DEFAULT NULL,
  `replaces_shift_assignment_id` bigint DEFAULT NULL,
  `room_id` bigint NOT NULL,
  `shift_id` bigint NOT NULL,
  `staff_id` bigint NOT NULL,
  `staff_schedule_id` bigint NOT NULL,
  `chair_id` bigint DEFAULT NULL,
  PRIMARY KEY (`shift_assignment_id`),
  UNIQUE KEY `uk_dsa_active_staff_shift` (`active_slot_key`),
  KEY `idx_dsa_branch_date_shift_room` (`branch_id`,`work_date`,`shift_id`,`room_id`,`status`),
  KEY `idx_dsa_staff_date_status` (`staff_id`,`work_date`,`status`),
  KEY `idx_dsa_schedule` (`staff_schedule_id`),
  KEY `FKghhw5hmqstvql9ln20d6sf544` (`created_by`),
  KEY `FK4hh8rn9lwltjlc38qrittqt59` (`leave_request_id`),
  KEY `FKdv2ipm9sor6db8p5s1wf96r4s` (`replaced_by_user_id`),
  KEY `FKncooatxjn2ipsqr179c1mct88` (`replaced_for_staff_id`),
  KEY `FK1h9qjtem7kkiw5loi6glu180u` (`replaces_shift_assignment_id`),
  KEY `FKfx89eew6rvkm9b8tyntchro0m` (`room_id`),
  KEY `FKt762vnrtsw9alyw8y3c8ghqy1` (`shift_id`),
  KEY `FK3w5jajuegw3cnvbiwjr9mcby5` (`chair_id`),
  CONSTRAINT `FK1h9qjtem7kkiw5loi6glu180u` FOREIGN KEY (`replaces_shift_assignment_id`) REFERENCES `doctor_shift_assignments` (`shift_assignment_id`),
  CONSTRAINT `FK3w5jajuegw3cnvbiwjr9mcby5` FOREIGN KEY (`chair_id`) REFERENCES `dental_chairs` (`chair_id`),
  CONSTRAINT `FK4hh8rn9lwltjlc38qrittqt59` FOREIGN KEY (`leave_request_id`) REFERENCES `leave_requests` (`leave_id`),
  CONSTRAINT `FKamt30jq6ym6nsih48pxlucwjl` FOREIGN KEY (`staff_id`) REFERENCES `staff_profiles` (`staff_id`),
  CONSTRAINT `FKbvkjp17dtdmy05xf1qu5ewsdc` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`),
  CONSTRAINT `FKbwim50s82uhcfx3kyu4dl3otd` FOREIGN KEY (`staff_schedule_id`) REFERENCES `staff_schedules` (`schedule_id`),
  CONSTRAINT `FKdv2ipm9sor6db8p5s1wf96r4s` FOREIGN KEY (`replaced_by_user_id`) REFERENCES `users` (`user_id`),
  CONSTRAINT `FKfx89eew6rvkm9b8tyntchro0m` FOREIGN KEY (`room_id`) REFERENCES `rooms` (`room_id`),
  CONSTRAINT `FKghhw5hmqstvql9ln20d6sf544` FOREIGN KEY (`created_by`) REFERENCES `users` (`user_id`),
  CONSTRAINT `FKncooatxjn2ipsqr179c1mct88` FOREIGN KEY (`replaced_for_staff_id`) REFERENCES `staff_profiles` (`staff_id`),
  CONSTRAINT `FKt762vnrtsw9alyw8y3c8ghqy1` FOREIGN KEY (`shift_id`) REFERENCES `work_shifts` (`shift_id`)
) ENGINE=InnoDB AUTO_INCREMENT=149 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `doctor_shift_assignments`
--

LOCK TABLES `doctor_shift_assignments` WRITE;
/*!40000 ALTER TABLE `doctor_shift_assignments` DISABLE KEYS */;
INSERT INTO `doctor_shift_assignments` VALUES (1,'8#2026-11-25#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-25',1,NULL,NULL,NULL,NULL,NULL,1,4,8,73,NULL),(2,'8#2026-11-25#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-25',1,NULL,NULL,NULL,NULL,NULL,1,5,8,78,NULL),(3,'8#2026-11-25#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-25',1,NULL,NULL,NULL,NULL,NULL,1,6,8,68,NULL),(4,'8#2026-11-26#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-26',1,NULL,NULL,NULL,NULL,NULL,1,4,8,103,NULL),(5,'8#2026-11-26#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-26',1,NULL,NULL,NULL,NULL,NULL,1,5,8,108,NULL),(6,'8#2026-11-26#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-26',1,NULL,NULL,NULL,NULL,NULL,1,6,8,98,NULL),(7,'8#2026-11-27#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-27',1,NULL,NULL,NULL,NULL,NULL,1,4,8,133,NULL),(8,'8#2026-11-27#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-27',1,NULL,NULL,NULL,NULL,NULL,1,5,8,138,NULL),(9,'8#2026-11-27#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-27',1,NULL,NULL,NULL,NULL,NULL,1,6,8,128,NULL),(10,'8#2026-11-28#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-28',1,NULL,NULL,NULL,NULL,NULL,1,4,8,163,NULL),(11,'8#2026-11-28#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-28',1,NULL,NULL,NULL,NULL,NULL,1,5,8,168,NULL),(12,'8#2026-11-28#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-28',1,NULL,NULL,NULL,NULL,NULL,1,6,8,158,NULL),(13,'8#2026-11-29#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-29',1,NULL,NULL,NULL,NULL,NULL,1,4,8,193,NULL),(14,'8#2026-11-29#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-29',1,NULL,NULL,NULL,NULL,NULL,1,5,8,198,NULL),(15,'8#2026-11-29#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-29',1,NULL,NULL,NULL,NULL,NULL,1,6,8,188,NULL),(16,'8#2026-11-30#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-30',1,NULL,NULL,NULL,NULL,NULL,1,4,8,223,NULL),(17,'8#2026-11-30#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-30',1,NULL,NULL,NULL,NULL,NULL,1,5,8,228,NULL),(18,'8#2026-11-30#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-30',1,NULL,NULL,NULL,NULL,NULL,1,6,8,218,NULL),(19,'8#2026-12-01#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-12-01',1,NULL,NULL,NULL,NULL,NULL,1,4,8,253,NULL),(20,'8#2026-12-01#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-12-01',1,NULL,NULL,NULL,NULL,NULL,1,5,8,258,NULL),(21,'8#2026-12-01#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-12-01',1,NULL,NULL,NULL,NULL,NULL,1,6,8,248,NULL),(22,'9#2026-11-25#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-25',1,NULL,NULL,NULL,NULL,NULL,1,4,9,72,NULL),(23,'9#2026-11-25#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-25',1,NULL,NULL,NULL,NULL,NULL,1,5,9,77,NULL),(24,'9#2026-11-25#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-25',1,NULL,NULL,NULL,NULL,NULL,1,6,9,67,NULL),(25,'9#2026-11-26#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-26',1,NULL,NULL,NULL,NULL,NULL,1,4,9,102,NULL),(26,'9#2026-11-26#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-26',1,NULL,NULL,NULL,NULL,NULL,1,5,9,107,NULL),(27,'9#2026-11-26#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-26',1,NULL,NULL,NULL,NULL,NULL,1,6,9,97,NULL),(28,'9#2026-11-27#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-27',1,NULL,NULL,NULL,NULL,NULL,1,4,9,132,NULL),(29,'9#2026-11-27#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-27',1,NULL,NULL,NULL,NULL,NULL,1,5,9,137,NULL),(30,'9#2026-11-27#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-27',1,NULL,NULL,NULL,NULL,NULL,1,6,9,127,NULL),(31,NULL,'PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','CANCELLED','2026-11-28 16:42:37.072221','2026-11-28',1,NULL,NULL,NULL,NULL,NULL,1,4,9,162,NULL),(32,NULL,'PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','CANCELLED','2026-11-28 16:42:47.671494','2026-11-28',1,NULL,NULL,NULL,NULL,NULL,1,5,9,167,NULL),(33,'9#2026-11-28#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-28',1,NULL,NULL,NULL,NULL,NULL,1,6,9,157,NULL),(34,NULL,'PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','CANCELLED','2026-11-28 22:13:39.881599','2026-11-29',1,NULL,NULL,NULL,NULL,NULL,1,4,9,192,NULL),(35,'9#2026-11-29#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-29',1,NULL,NULL,NULL,NULL,NULL,1,5,9,197,NULL),(36,'9#2026-11-29#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-29',1,NULL,NULL,NULL,NULL,NULL,1,6,9,187,NULL),(37,'9#2026-11-30#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-30',1,NULL,NULL,NULL,NULL,NULL,1,4,9,222,NULL),(38,'9#2026-11-30#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-30',1,NULL,NULL,NULL,NULL,NULL,1,5,9,227,NULL),(39,'9#2026-11-30#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-30',1,NULL,NULL,NULL,NULL,NULL,1,6,9,217,NULL),(40,'9#2026-12-01#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-12-01',1,NULL,NULL,NULL,NULL,NULL,1,4,9,252,NULL),(41,'9#2026-12-01#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-12-01',1,NULL,NULL,NULL,NULL,NULL,1,5,9,257,NULL),(42,'9#2026-12-01#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-12-01',1,NULL,NULL,NULL,NULL,NULL,1,6,9,247,NULL),(43,'16#2026-11-25#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-25',1,NULL,NULL,NULL,NULL,NULL,1,4,16,71,NULL),(44,'16#2026-11-25#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-25',1,NULL,NULL,NULL,NULL,NULL,1,5,16,76,NULL),(45,'16#2026-11-25#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-25',1,NULL,NULL,NULL,NULL,NULL,1,6,16,66,NULL),(46,'16#2026-11-26#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-26',1,NULL,NULL,NULL,NULL,NULL,1,4,16,101,NULL),(47,'16#2026-11-26#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-26',1,NULL,NULL,NULL,NULL,NULL,1,5,16,106,NULL),(48,'16#2026-11-26#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-26',1,NULL,NULL,NULL,NULL,NULL,1,6,16,96,NULL),(49,'16#2026-11-27#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-27',1,NULL,NULL,NULL,NULL,NULL,1,4,16,131,NULL),(50,'16#2026-11-27#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-27',1,NULL,NULL,NULL,NULL,NULL,1,5,16,136,NULL),(51,'16#2026-11-27#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-27',1,NULL,NULL,NULL,NULL,NULL,1,6,16,126,NULL),(52,'16#2026-11-28#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-28',1,NULL,NULL,NULL,NULL,NULL,1,4,16,161,NULL),(53,'16#2026-11-28#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-28',1,NULL,NULL,NULL,NULL,NULL,1,5,16,166,NULL),(54,'16#2026-11-28#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-28',1,NULL,NULL,NULL,NULL,NULL,1,6,16,156,NULL),(55,'16#2026-11-29#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-29',1,NULL,NULL,NULL,NULL,NULL,1,4,16,191,NULL),(56,'16#2026-11-29#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-29',1,NULL,NULL,NULL,NULL,NULL,1,5,16,196,NULL),(57,'16#2026-11-29#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-29',1,NULL,NULL,NULL,NULL,NULL,1,6,16,186,NULL),(58,'16#2026-11-30#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-30',1,NULL,NULL,NULL,NULL,NULL,1,4,16,221,NULL),(59,'16#2026-11-30#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-30',1,NULL,NULL,NULL,NULL,NULL,1,5,16,226,NULL),(60,'16#2026-11-30#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-30',1,NULL,NULL,NULL,NULL,NULL,1,6,16,216,NULL),(61,'16#2026-12-01#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-12-01',1,NULL,NULL,NULL,NULL,NULL,1,4,16,251,NULL),(62,'16#2026-12-01#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-12-01',1,NULL,NULL,NULL,NULL,NULL,1,5,16,256,NULL),(63,'16#2026-12-01#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-12-01',1,NULL,NULL,NULL,NULL,NULL,1,6,16,246,NULL),(64,'17#2026-11-25#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-25',1,NULL,NULL,NULL,NULL,NULL,1,4,17,70,NULL),(65,'17#2026-11-25#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-25',1,NULL,NULL,NULL,NULL,NULL,1,5,17,75,NULL),(66,'17#2026-11-25#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-25',1,NULL,NULL,NULL,NULL,NULL,1,6,17,65,NULL),(67,'17#2026-11-26#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-26',1,NULL,NULL,NULL,NULL,NULL,1,4,17,100,NULL),(68,'17#2026-11-26#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-26',1,NULL,NULL,NULL,NULL,NULL,1,5,17,105,NULL),(69,'17#2026-11-26#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-26',1,NULL,NULL,NULL,NULL,NULL,1,6,17,95,NULL),(70,'17#2026-11-27#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-27',1,NULL,NULL,NULL,NULL,NULL,1,4,17,130,NULL),(71,'17#2026-11-27#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-27',1,NULL,NULL,NULL,NULL,NULL,1,5,17,135,NULL),(72,'17#2026-11-27#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-27',1,NULL,NULL,NULL,NULL,NULL,1,6,17,125,NULL),(73,NULL,'PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','CANCELLED','2026-11-28 16:42:40.483703','2026-11-28',1,NULL,NULL,NULL,NULL,NULL,1,4,17,160,NULL),(74,NULL,'PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','CANCELLED','2026-11-28 16:42:51.344693','2026-11-28',1,NULL,NULL,NULL,NULL,NULL,1,5,17,165,NULL),(75,NULL,'PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','CANCELLED','2026-11-28 17:00:52.810160','2026-11-28',1,NULL,NULL,NULL,NULL,NULL,1,6,17,155,NULL),(76,NULL,'PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','CANCELLED','2026-11-28 22:18:59.854010','2026-11-29',1,NULL,NULL,NULL,NULL,NULL,1,4,17,190,NULL),(77,'17#2026-11-29#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-29',1,NULL,NULL,NULL,NULL,NULL,1,5,17,195,NULL),(78,'17#2026-11-29#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-29',1,NULL,NULL,NULL,NULL,NULL,1,6,17,185,NULL),(79,'17#2026-11-30#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-30',1,NULL,NULL,NULL,NULL,NULL,1,4,17,220,NULL),(80,'17#2026-11-30#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-30',1,NULL,NULL,NULL,NULL,NULL,1,5,17,225,NULL),(81,'17#2026-11-30#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-30',1,NULL,NULL,NULL,NULL,NULL,1,6,17,215,NULL),(82,'17#2026-12-01#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-12-01',1,NULL,NULL,NULL,NULL,NULL,1,4,17,250,NULL),(83,'17#2026-12-01#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-12-01',1,NULL,NULL,NULL,NULL,NULL,1,5,17,255,NULL),(84,'17#2026-12-01#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-12-01',1,NULL,NULL,NULL,NULL,NULL,1,6,17,245,NULL),(85,'18#2026-11-25#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-25',1,NULL,NULL,NULL,NULL,NULL,1,4,18,69,NULL),(86,'18#2026-11-25#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-25',1,NULL,NULL,NULL,NULL,NULL,1,5,18,74,NULL),(87,'18#2026-11-25#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-25',1,NULL,NULL,NULL,NULL,NULL,1,6,18,64,NULL),(88,'18#2026-11-26#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-26',1,NULL,NULL,NULL,NULL,NULL,1,4,18,99,NULL),(89,'18#2026-11-26#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-26',1,NULL,NULL,NULL,NULL,NULL,1,5,18,104,NULL),(90,'18#2026-11-26#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-26',1,NULL,NULL,NULL,NULL,NULL,1,6,18,94,NULL),(91,'18#2026-11-27#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-27',1,NULL,NULL,NULL,NULL,NULL,1,4,18,129,NULL),(92,'18#2026-11-27#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-27',1,NULL,NULL,NULL,NULL,NULL,1,5,18,134,NULL),(93,'18#2026-11-27#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-27',1,NULL,NULL,NULL,NULL,NULL,1,6,18,124,NULL),(94,NULL,'PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','CANCELLED','2026-11-28 16:42:42.639661','2026-11-28',1,NULL,NULL,NULL,NULL,NULL,1,4,18,159,NULL),(95,NULL,'PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','CANCELLED','2026-11-28 16:42:54.362438','2026-11-28',1,NULL,NULL,NULL,NULL,NULL,1,5,18,164,NULL),(96,'18#2026-11-28#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-28',1,NULL,NULL,NULL,NULL,NULL,1,6,18,154,NULL),(97,'18#2026-11-29#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-29',1,NULL,NULL,NULL,NULL,NULL,1,4,18,189,NULL),(98,'18#2026-11-29#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-29',1,NULL,NULL,NULL,NULL,NULL,1,5,18,194,NULL),(99,'18#2026-11-29#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-29',1,NULL,NULL,NULL,NULL,NULL,1,6,18,184,NULL),(100,'18#2026-11-30#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-30',1,NULL,NULL,NULL,NULL,NULL,1,4,18,219,NULL),(101,'18#2026-11-30#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-30',1,NULL,NULL,NULL,NULL,NULL,1,5,18,224,NULL),(102,'18#2026-11-30#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-11-30',1,NULL,NULL,NULL,NULL,NULL,1,6,18,214,NULL),(103,'18#2026-12-01#4','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-12-01',1,NULL,NULL,NULL,NULL,NULL,1,4,18,249,NULL),(104,'18#2026-12-01#5','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-12-01',1,NULL,NULL,NULL,NULL,NULL,1,5,18,254,NULL),(105,'18#2026-12-01#6','PRIMARY','2026-11-25 22:23:35.000000','Datatest ca kham',NULL,_binary '\0','ACTIVE','2026-11-25 22:23:35.000000','2026-12-01',1,NULL,NULL,NULL,NULL,NULL,1,6,18,244,NULL),(143,NULL,'CO_ATTENDING','2026-11-28 16:45:41.607563',NULL,NULL,_binary '\0','CANCELLED','2026-11-28 16:46:06.241563','2026-11-28',499,4,NULL,NULL,NULL,NULL,8,17,24,344,NULL),(144,NULL,'CO_ATTENDING','2026-11-28 16:45:46.200213',NULL,NULL,_binary '\0','CANCELLED','2026-11-28 16:45:57.442049','2026-11-28',499,4,NULL,NULL,NULL,NULL,9,17,26,345,NULL),(145,'24#2026-11-28#17','CO_ATTENDING','2026-11-28 16:46:12.658233',NULL,NULL,_binary '\0','ACTIVE','2026-11-28 16:46:12.658233','2026-11-28',499,4,NULL,NULL,NULL,NULL,8,17,24,344,8),(146,NULL,'CO_ATTENDING','2026-11-28 16:46:39.465839',NULL,NULL,_binary '\0','CANCELLED','2026-11-28 16:46:44.028928','2026-11-28',499,4,NULL,NULL,NULL,NULL,9,17,26,345,NULL),(147,'26#2026-11-28#17','CO_ATTENDING','2026-11-28 16:46:49.077972',NULL,NULL,_binary '\0','ACTIVE','2026-11-28 16:46:49.077972','2026-11-28',499,4,NULL,NULL,NULL,NULL,9,17,26,345,10),(148,'24#2026-11-28#18','CO_ATTENDING','2026-11-28 17:01:06.998926',NULL,NULL,_binary '\0','ACTIVE','2026-11-28 17:01:06.998926','2026-11-28',499,4,NULL,NULL,NULL,NULL,8,18,24,346,NULL);
/*!40000 ALTER TABLE `doctor_shift_assignments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `doctor_shift_replacement_logs`
--

DROP TABLE IF EXISTS `doctor_shift_replacement_logs`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `doctor_shift_replacement_logs` (
  `replacement_log_id` bigint NOT NULL AUTO_INCREMENT,
  `is_emergency` bit(1) NOT NULL,
  `needs_reassignment_count` int NOT NULL,
  `replaced_at` datetime(6) NOT NULL,
  `replacement_reason` varchar(500) NOT NULL,
  `room_permission_overridden` bit(1) NOT NULL,
  `transferred_appointment_count` int NOT NULL,
  `work_date` date NOT NULL,
  `branch_id` bigint NOT NULL,
  `leave_request_id` bigint DEFAULT NULL,
  `original_shift_assignment_id` bigint NOT NULL,
  `replaced_by_user_id` bigint NOT NULL,
  `replaced_for_staff_id` bigint NOT NULL,
  `replacement_shift_assignment_id` bigint NOT NULL,
  `replacement_staff_id` bigint NOT NULL,
  `room_id` bigint NOT NULL,
  `shift_id` bigint NOT NULL,
  PRIMARY KEY (`replacement_log_id`),
  KEY `idx_dsrl_branch_date` (`branch_id`,`work_date`),
  KEY `idx_dsrl_orig_staff` (`replaced_for_staff_id`,`work_date`),
  KEY `idx_dsrl_repl_staff` (`replacement_staff_id`,`work_date`),
  KEY `FKj6hhruuaieb9y64tpnl9p08rv` (`leave_request_id`),
  KEY `FKdpi9jno5vfjfna14dqxsf4su5` (`original_shift_assignment_id`),
  KEY `FKas9cwudnwsanhme41o0f7snx9` (`replaced_by_user_id`),
  KEY `FK1s6ustfuwvpby7ctpcqd9wmg2` (`replacement_shift_assignment_id`),
  KEY `FK1alyn0j8c8inumc6dl0q5u9vt` (`room_id`),
  KEY `FK7aepvocrxydr7lq46fndygvgf` (`shift_id`),
  CONSTRAINT `FK1alyn0j8c8inumc6dl0q5u9vt` FOREIGN KEY (`room_id`) REFERENCES `rooms` (`room_id`),
  CONSTRAINT `FK1s6ustfuwvpby7ctpcqd9wmg2` FOREIGN KEY (`replacement_shift_assignment_id`) REFERENCES `doctor_shift_assignments` (`shift_assignment_id`),
  CONSTRAINT `FK6ib62c1rppxjrlwpr80di6a88` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`),
  CONSTRAINT `FK7aepvocrxydr7lq46fndygvgf` FOREIGN KEY (`shift_id`) REFERENCES `work_shifts` (`shift_id`),
  CONSTRAINT `FK7h6vvg8knm32s3domrytbndh6` FOREIGN KEY (`replacement_staff_id`) REFERENCES `staff_profiles` (`staff_id`),
  CONSTRAINT `FKas9cwudnwsanhme41o0f7snx9` FOREIGN KEY (`replaced_by_user_id`) REFERENCES `users` (`user_id`),
  CONSTRAINT `FKd5xvxliycunoixymboqo8tmer` FOREIGN KEY (`replaced_for_staff_id`) REFERENCES `staff_profiles` (`staff_id`),
  CONSTRAINT `FKdpi9jno5vfjfna14dqxsf4su5` FOREIGN KEY (`original_shift_assignment_id`) REFERENCES `doctor_shift_assignments` (`shift_assignment_id`),
  CONSTRAINT `FKj6hhruuaieb9y64tpnl9p08rv` FOREIGN KEY (`leave_request_id`) REFERENCES `leave_requests` (`leave_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `doctor_shift_replacement_logs`
--

LOCK TABLES `doctor_shift_replacement_logs` WRITE;
/*!40000 ALTER TABLE `doctor_shift_replacement_logs` DISABLE KEYS */;
/*!40000 ALTER TABLE `doctor_shift_replacement_logs` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `emr_attachments`
--

DROP TABLE IF EXISTS `emr_attachments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `emr_attachments` (
  `attachment_id` bigint NOT NULL AUTO_INCREMENT,
  `byte_size` bigint NOT NULL,
  `caption` varchar(255) DEFAULT NULL,
  `captured_at` datetime(6) DEFAULT NULL,
  `mime_type` varchar(255) NOT NULL,
  `original_name` varchar(255) NOT NULL,
  `sha256` varchar(64) NOT NULL,
  `source_photo_id` bigint DEFAULT NULL,
  `storage_name` varchar(255) NOT NULL,
  `version_id` bigint NOT NULL,
  PRIMARY KEY (`attachment_id`),
  KEY `FK41ae8f9yarmaolgdg70uiosuj` (`version_id`),
  CONSTRAINT `FK41ae8f9yarmaolgdg70uiosuj` FOREIGN KEY (`version_id`) REFERENCES `emr_record_versions` (`version_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `emr_attachments`
--

LOCK TABLES `emr_attachments` WRITE;
/*!40000 ALTER TABLE `emr_attachments` DISABLE KEYS */;
/*!40000 ALTER TABLE `emr_attachments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `emr_audit_events`
--

DROP TABLE IF EXISTS `emr_audit_events`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `emr_audit_events` (
  `event_id` bigint NOT NULL AUTO_INCREMENT,
  `action` varchar(50) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `details` varchar(1000) DEFAULT NULL,
  `actor_user_id` bigint DEFAULT NULL,
  `record_id` bigint NOT NULL,
  `version_id` bigint DEFAULT NULL,
  PRIMARY KEY (`event_id`),
  KEY `idx_emr_audit_record_time` (`record_id`,`created_at`),
  KEY `FKnl7x0xout552m670rpsdcqa23` (`actor_user_id`),
  KEY `FK6w80mwqmd5spcrbdoi6kh838v` (`version_id`),
  CONSTRAINT `FK6w80mwqmd5spcrbdoi6kh838v` FOREIGN KEY (`version_id`) REFERENCES `emr_record_versions` (`version_id`),
  CONSTRAINT `FKcgj3btdov6frclmiinvkq3yrn` FOREIGN KEY (`record_id`) REFERENCES `emr_records` (`record_id`),
  CONSTRAINT `FKnl7x0xout552m670rpsdcqa23` FOREIGN KEY (`actor_user_id`) REFERENCES `users` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `emr_audit_events`
--

LOCK TABLES `emr_audit_events` WRITE;
/*!40000 ALTER TABLE `emr_audit_events` DISABLE KEYS */;
INSERT INTO `emr_audit_events` VALUES (1,'CREATE_DRAFT','2026-11-08 22:38:41.736180','Tạo bệnh án từ lượt khám V890BCB349F324BC4.',4,1,1);
/*!40000 ALTER TABLE `emr_audit_events` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `emr_documents`
--

DROP TABLE IF EXISTS `emr_documents`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `emr_documents` (
  `document_id` bigint NOT NULL AUTO_INCREMENT,
  `content_json` json NOT NULL,
  `document_code` varchar(50) NOT NULL,
  `document_hash` varchar(64) NOT NULL,
  `document_type` varchar(40) NOT NULL,
  `sort_order` int NOT NULL,
  `template_version` int NOT NULL,
  `title` varchar(200) NOT NULL,
  `version_id` bigint NOT NULL,
  PRIMARY KEY (`document_id`),
  UNIQUE KEY `uk_emr_version_document` (`version_id`,`document_code`),
  CONSTRAINT `FKsdf8ugxmprdeiwt767ry2t621` FOREIGN KEY (`version_id`) REFERENCES `emr_record_versions` (`version_id`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `emr_documents`
--

LOCK TABLES `emr_documents` WRITE;
/*!40000 ALTER TABLE `emr_documents` DISABLE KEYS */;
INSERT INTO `emr_documents` VALUES (1,'{\"manual\": {}, \"source\": {\"visit\": {\"notes\": null, \"status\": \"WAITING_PAYMENT\", \"visitId\": 21, \"checkInAt\": \"2026-11-08T22:32:51\", \"visitCode\": \"V890BCB349F324BC4\", \"visitType\": \"APPOINTMENT\", \"branchCode\": \"CN01\", \"branchName\": \"Cơ sở Quận 1\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": null, \"doctorLicense\": \"bác sĩ lâm sàng\", \"initialSymptoms\": \"1\"}, \"xrays\": [], \"photos\": [], \"patient\": {\"age\": 7, \"dob\": \"2018-11-23\", \"gender\": \"Nam\", \"address\": \"hòa lạc\", \"fullName\": \"Huy Hoang Quang\", \"profileId\": 14, \"patientCode\": \"BNC84AA3F701AC4AC1\", \"phoneNumber\": \"01111111111\", \"guardianName\": \"patient1\", \"hasAllergies\": false, \"idCardNumber\": \"012004001234\", \"guardianPhone\": \"01111111111\", \"allergyDetails\": \"\", \"guardianRelationship\": \"con\", \"hasUnderlyingDisease\": false, \"cardiovascularDetails\": null, \"healthInsuranceNumber\": null, \"hasCardiovascularDisease\": false, \"underlyingDiseaseDetails\": null}, \"clinical\": {\"examTime\": \"2026-11-08T22:32:51\", \"odontogram\": null, \"vitalSigns\": null, \"extraoralExam\": \"NORMAL\", \"intraoralExam\": \"MEDIUM\", \"chiefComplaint\": \"1\", \"historyIllness\": null, \"periodontalStatus\": \"HEALTHY\", \"summaryAssessment\": null}, \"diagnoses\": [{\"type\": \"MAIN\", \"notes\": null, \"icd10Code\": \"K01.1\", \"diagnosisId\": 9, \"toothNumbers\": \"41, 42, 43, 44, 45, 46, 47, 48\", \"diagnosisText\": \"Răng khôn mọc kẹt / mọc ngầm\", \"diseaseNameEn\": \"Impacted teeth\", \"diseaseNameVi\": \"Răng khôn mọc kẹt / mọc ngầm\"}], \"laboOrders\": [], \"vitalSigns\": {\"pulse\": \"\", \"weight\": \"\", \"temperature\": \"\", \"bloodPressure\": \"\", \"respiratoryRate\": \"\"}, \"visitHistory\": [], \"prescriptions\": [{\"items\": [{\"unit\": \"Viên\", \"dosage\": \"Theo chỉ dẫn\", \"drugName\": \"Rodogyl\", \"quantity\": 20.0, \"unitPrice\": 7000.0, \"durationDays\": 5, \"activeIngredient\": \"\", \"usageInstruction\": \"Ngày uống 2 lần, mỗi lần 2 viên trong bữa ăn\"}, {\"unit\": \"Chai\", \"dosage\": \"Theo chỉ dẫn\", \"drugName\": \"Nước súc miệng Kin Gingival 0.12%\", \"quantity\": 1.0, \"unitPrice\": 130000.0, \"durationDays\": 5, \"activeIngredient\": \"\", \"usageInstruction\": \"Súc miệng ngày 2 lần sau đánh răng sáng và tối\"}], \"status\": \"PENDING\", \"doctorName\": \"bác sĩ huytest1\", \"adviceNotes\": \"Dùng chỉ tơ nha khoa sau mỗi bữa ăn. Chải răng đúng góc 45 độ dọc thân răng. Uống thuốc đều đặn đủ liệu trình.\", \"followupDate\": \"2026-11-22\", \"diagnosisText\": \"K01.1 - Răng khôn mọc kẹt / mọc ngầm\", \"prescriptionCode\": \"DT2282280\"}], \"treatmentPlans\": [{\"code\": \"KHDT52265896\", \"name\": \"Kế hoạch điều trị: Mẫu Trám răng sâu phục hồi Composite (R-41,42,43,44,45,46,47,48)\", \"notes\": \"[Chẩn đoán: [K01.1] Răng khôn mọc kẹt / mọc ngầm (R-41, R-42, R-43, R-44, R-45, R-46, R-47, R-48)] | Lập phác đồ theo chẩn đoán chuyên môn\", \"stages\": [{\"name\": \"[CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite\", \"status\": \"COMPLETED\", \"expectedEndDate\": \"2026-11-08\"}, {\"name\": \"[CĐ #1] Giai đoạn 2\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 3\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 4\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 5\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 6\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}], \"status\": \"IN_PROGRESS\"}], \"intervenedTeeth\": [\"41\", \"42\", \"43\", \"44\", \"45\", \"46\", \"47\", \"48\"], \"toothProcedures\": [{\"price\": 100000.0, \"tooth\": \"41\", \"status\": \"COMPLETED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:19\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}, {\"price\": 200000.0, \"tooth\": \"41\", \"status\": \"COMPLETED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:19\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}, {\"price\": 100000.0, \"tooth\": \"41\", \"status\": \"CANCELLED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:12\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}, {\"price\": 200000.0, \"tooth\": \"41\", \"status\": \"CANCELLED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:12\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}], \"treatmentSummary\": \"Đã thực hiện: Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Chụp X-quang quanh chóp (Periapical) (R: Toàn hàm). Hẹn tái khám ngày: 22/11/2026.\", \"performedServices\": [{\"status\": \"COMPLETED\", \"quantity\": 1.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 100000.0, \"completedAt\": \"2026-11-08T22:38:19\", \"performedId\": 57, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: nhổ răng số 1 ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"COMPLETED\", \"quantity\": 2.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 200000.0, \"completedAt\": \"2026-11-08T22:38:19\", \"performedId\": 56, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"CANCELLED\", \"quantity\": 1.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 100000.0, \"completedAt\": \"2026-11-08T22:38:12\", \"performedId\": 55, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: nhổ răng số 1 ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"CANCELLED\", \"quantity\": 2.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 200000.0, \"completedAt\": \"2026-11-08T22:38:12\", \"performedId\": 54, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"COMPLETED\", \"quantity\": 1.0, \"unitPrice\": 50000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 50000.0, \"completedAt\": \"2026-11-08T22:34:08\", \"performedId\": 53, \"serviceCode\": \"CLS-XQ-CHOP\", \"serviceName\": \"Chụp X-quang quanh chóp (Periapical)\", \"toothNumbers\": \"Toàn hàm\", \"clinicalNotes\": \"Chỉ định cận lâm sàng [CĐ3308]: Chụp X-quang quanh chóp (Periapical) - Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường\", \"discountAmount\": 0.0}], \"toothInterventions\": {\"41\": {\"notes\": [], \"tooth\": \"41\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": [\"Xét nghiệm máu đông (PT/APTT/INR)\"]}, \"42\": {\"notes\": [], \"tooth\": \"42\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"43\": {\"notes\": [], \"tooth\": \"43\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"44\": {\"notes\": [], \"tooth\": \"44\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"45\": {\"notes\": [], \"tooth\": \"45\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"46\": {\"notes\": [], \"tooth\": \"46\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"47\": {\"notes\": [], \"tooth\": \"47\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"48\": {\"notes\": [], \"tooth\": \"48\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}}, \"toothProcedureSummary\": [\"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Chụp X-quang quanh chóp (Periapical) (bác sĩ huytest1)\"]}}','COVER','855dfadeb5e0f08bf407a0b4c972040c65f069969afb71739bc20d660cfb5891','COVER',10,1,'Bìa hồ sơ bệnh án',1),(2,'{\"manual\": {}, \"source\": {\"visit\": {\"notes\": null, \"status\": \"WAITING_PAYMENT\", \"visitId\": 21, \"checkInAt\": \"2026-11-08T22:32:51\", \"visitCode\": \"V890BCB349F324BC4\", \"visitType\": \"APPOINTMENT\", \"branchCode\": \"CN01\", \"branchName\": \"Cơ sở Quận 1\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": null, \"doctorLicense\": \"bác sĩ lâm sàng\", \"initialSymptoms\": \"1\"}, \"xrays\": [], \"photos\": [], \"patient\": {\"age\": 7, \"dob\": \"2018-11-23\", \"gender\": \"Nam\", \"address\": \"hòa lạc\", \"fullName\": \"Huy Hoang Quang\", \"profileId\": 14, \"patientCode\": \"BNC84AA3F701AC4AC1\", \"phoneNumber\": \"01111111111\", \"guardianName\": \"patient1\", \"hasAllergies\": false, \"idCardNumber\": \"012004001234\", \"guardianPhone\": \"01111111111\", \"allergyDetails\": \"\", \"guardianRelationship\": \"con\", \"hasUnderlyingDisease\": false, \"cardiovascularDetails\": null, \"healthInsuranceNumber\": null, \"hasCardiovascularDisease\": false, \"underlyingDiseaseDetails\": null}, \"clinical\": {\"examTime\": \"2026-11-08T22:32:51\", \"odontogram\": null, \"vitalSigns\": null, \"extraoralExam\": \"NORMAL\", \"intraoralExam\": \"MEDIUM\", \"chiefComplaint\": \"1\", \"historyIllness\": null, \"periodontalStatus\": \"HEALTHY\", \"summaryAssessment\": null}, \"diagnoses\": [{\"type\": \"MAIN\", \"notes\": null, \"icd10Code\": \"K01.1\", \"diagnosisId\": 9, \"toothNumbers\": \"41, 42, 43, 44, 45, 46, 47, 48\", \"diagnosisText\": \"Răng khôn mọc kẹt / mọc ngầm\", \"diseaseNameEn\": \"Impacted teeth\", \"diseaseNameVi\": \"Răng khôn mọc kẹt / mọc ngầm\"}], \"laboOrders\": [], \"vitalSigns\": {\"pulse\": \"\", \"weight\": \"\", \"temperature\": \"\", \"bloodPressure\": \"\", \"respiratoryRate\": \"\"}, \"visitHistory\": [], \"prescriptions\": [{\"items\": [{\"unit\": \"Viên\", \"dosage\": \"Theo chỉ dẫn\", \"drugName\": \"Rodogyl\", \"quantity\": 20.0, \"unitPrice\": 7000.0, \"durationDays\": 5, \"activeIngredient\": \"\", \"usageInstruction\": \"Ngày uống 2 lần, mỗi lần 2 viên trong bữa ăn\"}, {\"unit\": \"Chai\", \"dosage\": \"Theo chỉ dẫn\", \"drugName\": \"Nước súc miệng Kin Gingival 0.12%\", \"quantity\": 1.0, \"unitPrice\": 130000.0, \"durationDays\": 5, \"activeIngredient\": \"\", \"usageInstruction\": \"Súc miệng ngày 2 lần sau đánh răng sáng và tối\"}], \"status\": \"PENDING\", \"doctorName\": \"bác sĩ huytest1\", \"adviceNotes\": \"Dùng chỉ tơ nha khoa sau mỗi bữa ăn. Chải răng đúng góc 45 độ dọc thân răng. Uống thuốc đều đặn đủ liệu trình.\", \"followupDate\": \"2026-11-22\", \"diagnosisText\": \"K01.1 - Răng khôn mọc kẹt / mọc ngầm\", \"prescriptionCode\": \"DT2282280\"}], \"treatmentPlans\": [{\"code\": \"KHDT52265896\", \"name\": \"Kế hoạch điều trị: Mẫu Trám răng sâu phục hồi Composite (R-41,42,43,44,45,46,47,48)\", \"notes\": \"[Chẩn đoán: [K01.1] Răng khôn mọc kẹt / mọc ngầm (R-41, R-42, R-43, R-44, R-45, R-46, R-47, R-48)] | Lập phác đồ theo chẩn đoán chuyên môn\", \"stages\": [{\"name\": \"[CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite\", \"status\": \"COMPLETED\", \"expectedEndDate\": \"2026-11-08\"}, {\"name\": \"[CĐ #1] Giai đoạn 2\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 3\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 4\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 5\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 6\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}], \"status\": \"IN_PROGRESS\"}], \"intervenedTeeth\": [\"41\", \"42\", \"43\", \"44\", \"45\", \"46\", \"47\", \"48\"], \"toothProcedures\": [{\"price\": 100000.0, \"tooth\": \"41\", \"status\": \"COMPLETED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:19\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}, {\"price\": 200000.0, \"tooth\": \"41\", \"status\": \"COMPLETED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:19\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}, {\"price\": 100000.0, \"tooth\": \"41\", \"status\": \"CANCELLED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:12\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}, {\"price\": 200000.0, \"tooth\": \"41\", \"status\": \"CANCELLED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:12\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}], \"treatmentSummary\": \"Đã thực hiện: Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Chụp X-quang quanh chóp (Periapical) (R: Toàn hàm). Hẹn tái khám ngày: 22/11/2026.\", \"performedServices\": [{\"status\": \"COMPLETED\", \"quantity\": 1.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 100000.0, \"completedAt\": \"2026-11-08T22:38:19\", \"performedId\": 57, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: nhổ răng số 1 ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"COMPLETED\", \"quantity\": 2.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 200000.0, \"completedAt\": \"2026-11-08T22:38:19\", \"performedId\": 56, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"CANCELLED\", \"quantity\": 1.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 100000.0, \"completedAt\": \"2026-11-08T22:38:12\", \"performedId\": 55, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: nhổ răng số 1 ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"CANCELLED\", \"quantity\": 2.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 200000.0, \"completedAt\": \"2026-11-08T22:38:12\", \"performedId\": 54, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"COMPLETED\", \"quantity\": 1.0, \"unitPrice\": 50000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 50000.0, \"completedAt\": \"2026-11-08T22:34:08\", \"performedId\": 53, \"serviceCode\": \"CLS-XQ-CHOP\", \"serviceName\": \"Chụp X-quang quanh chóp (Periapical)\", \"toothNumbers\": \"Toàn hàm\", \"clinicalNotes\": \"Chỉ định cận lâm sàng [CĐ3308]: Chụp X-quang quanh chóp (Periapical) - Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường\", \"discountAmount\": 0.0}], \"toothInterventions\": {\"41\": {\"notes\": [], \"tooth\": \"41\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": [\"Xét nghiệm máu đông (PT/APTT/INR)\"]}, \"42\": {\"notes\": [], \"tooth\": \"42\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"43\": {\"notes\": [], \"tooth\": \"43\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"44\": {\"notes\": [], \"tooth\": \"44\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"45\": {\"notes\": [], \"tooth\": \"45\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"46\": {\"notes\": [], \"tooth\": \"46\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"47\": {\"notes\": [], \"tooth\": \"47\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"48\": {\"notes\": [], \"tooth\": \"48\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}}, \"toothProcedureSummary\": [\"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Chụp X-quang quanh chóp (Periapical) (bác sĩ huytest1)\"]}}','OUTPATIENT_DENTAL','17f0a08fe6e626abd21d25b53f4191758f7bdee292add460f2125fabdb0292a3','MEDICAL_RECORD',20,1,'Bệnh án ngoại trú Răng Hàm Mặt',1),(3,'{\"manual\": {}, \"source\": {\"visit\": {\"notes\": null, \"status\": \"WAITING_PAYMENT\", \"visitId\": 21, \"checkInAt\": \"2026-11-08T22:32:51\", \"visitCode\": \"V890BCB349F324BC4\", \"visitType\": \"APPOINTMENT\", \"branchCode\": \"CN01\", \"branchName\": \"Cơ sở Quận 1\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": null, \"doctorLicense\": \"bác sĩ lâm sàng\", \"initialSymptoms\": \"1\"}, \"xrays\": [], \"photos\": [], \"patient\": {\"age\": 7, \"dob\": \"2018-11-23\", \"gender\": \"Nam\", \"address\": \"hòa lạc\", \"fullName\": \"Huy Hoang Quang\", \"profileId\": 14, \"patientCode\": \"BNC84AA3F701AC4AC1\", \"phoneNumber\": \"01111111111\", \"guardianName\": \"patient1\", \"hasAllergies\": false, \"idCardNumber\": \"012004001234\", \"guardianPhone\": \"01111111111\", \"allergyDetails\": \"\", \"guardianRelationship\": \"con\", \"hasUnderlyingDisease\": false, \"cardiovascularDetails\": null, \"healthInsuranceNumber\": null, \"hasCardiovascularDisease\": false, \"underlyingDiseaseDetails\": null}, \"clinical\": {\"examTime\": \"2026-11-08T22:32:51\", \"odontogram\": null, \"vitalSigns\": null, \"extraoralExam\": \"NORMAL\", \"intraoralExam\": \"MEDIUM\", \"chiefComplaint\": \"1\", \"historyIllness\": null, \"periodontalStatus\": \"HEALTHY\", \"summaryAssessment\": null}, \"diagnoses\": [{\"type\": \"MAIN\", \"notes\": null, \"icd10Code\": \"K01.1\", \"diagnosisId\": 9, \"toothNumbers\": \"41, 42, 43, 44, 45, 46, 47, 48\", \"diagnosisText\": \"Răng khôn mọc kẹt / mọc ngầm\", \"diseaseNameEn\": \"Impacted teeth\", \"diseaseNameVi\": \"Răng khôn mọc kẹt / mọc ngầm\"}], \"laboOrders\": [], \"vitalSigns\": {\"pulse\": \"\", \"weight\": \"\", \"temperature\": \"\", \"bloodPressure\": \"\", \"respiratoryRate\": \"\"}, \"visitHistory\": [], \"prescriptions\": [{\"items\": [{\"unit\": \"Viên\", \"dosage\": \"Theo chỉ dẫn\", \"drugName\": \"Rodogyl\", \"quantity\": 20.0, \"unitPrice\": 7000.0, \"durationDays\": 5, \"activeIngredient\": \"\", \"usageInstruction\": \"Ngày uống 2 lần, mỗi lần 2 viên trong bữa ăn\"}, {\"unit\": \"Chai\", \"dosage\": \"Theo chỉ dẫn\", \"drugName\": \"Nước súc miệng Kin Gingival 0.12%\", \"quantity\": 1.0, \"unitPrice\": 130000.0, \"durationDays\": 5, \"activeIngredient\": \"\", \"usageInstruction\": \"Súc miệng ngày 2 lần sau đánh răng sáng và tối\"}], \"status\": \"PENDING\", \"doctorName\": \"bác sĩ huytest1\", \"adviceNotes\": \"Dùng chỉ tơ nha khoa sau mỗi bữa ăn. Chải răng đúng góc 45 độ dọc thân răng. Uống thuốc đều đặn đủ liệu trình.\", \"followupDate\": \"2026-11-22\", \"diagnosisText\": \"K01.1 - Răng khôn mọc kẹt / mọc ngầm\", \"prescriptionCode\": \"DT2282280\"}], \"treatmentPlans\": [{\"code\": \"KHDT52265896\", \"name\": \"Kế hoạch điều trị: Mẫu Trám răng sâu phục hồi Composite (R-41,42,43,44,45,46,47,48)\", \"notes\": \"[Chẩn đoán: [K01.1] Răng khôn mọc kẹt / mọc ngầm (R-41, R-42, R-43, R-44, R-45, R-46, R-47, R-48)] | Lập phác đồ theo chẩn đoán chuyên môn\", \"stages\": [{\"name\": \"[CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite\", \"status\": \"COMPLETED\", \"expectedEndDate\": \"2026-11-08\"}, {\"name\": \"[CĐ #1] Giai đoạn 2\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 3\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 4\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 5\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 6\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}], \"status\": \"IN_PROGRESS\"}], \"intervenedTeeth\": [\"41\", \"42\", \"43\", \"44\", \"45\", \"46\", \"47\", \"48\"], \"toothProcedures\": [{\"price\": 100000.0, \"tooth\": \"41\", \"status\": \"COMPLETED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:19\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}, {\"price\": 200000.0, \"tooth\": \"41\", \"status\": \"COMPLETED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:19\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}, {\"price\": 100000.0, \"tooth\": \"41\", \"status\": \"CANCELLED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:12\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}, {\"price\": 200000.0, \"tooth\": \"41\", \"status\": \"CANCELLED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:12\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}], \"treatmentSummary\": \"Đã thực hiện: Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Chụp X-quang quanh chóp (Periapical) (R: Toàn hàm). Hẹn tái khám ngày: 22/11/2026.\", \"performedServices\": [{\"status\": \"COMPLETED\", \"quantity\": 1.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 100000.0, \"completedAt\": \"2026-11-08T22:38:19\", \"performedId\": 57, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: nhổ răng số 1 ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"COMPLETED\", \"quantity\": 2.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 200000.0, \"completedAt\": \"2026-11-08T22:38:19\", \"performedId\": 56, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"CANCELLED\", \"quantity\": 1.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 100000.0, \"completedAt\": \"2026-11-08T22:38:12\", \"performedId\": 55, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: nhổ răng số 1 ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"CANCELLED\", \"quantity\": 2.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 200000.0, \"completedAt\": \"2026-11-08T22:38:12\", \"performedId\": 54, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"COMPLETED\", \"quantity\": 1.0, \"unitPrice\": 50000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 50000.0, \"completedAt\": \"2026-11-08T22:34:08\", \"performedId\": 53, \"serviceCode\": \"CLS-XQ-CHOP\", \"serviceName\": \"Chụp X-quang quanh chóp (Periapical)\", \"toothNumbers\": \"Toàn hàm\", \"clinicalNotes\": \"Chỉ định cận lâm sàng [CĐ3308]: Chụp X-quang quanh chóp (Periapical) - Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường\", \"discountAmount\": 0.0}], \"toothInterventions\": {\"41\": {\"notes\": [], \"tooth\": \"41\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": [\"Xét nghiệm máu đông (PT/APTT/INR)\"]}, \"42\": {\"notes\": [], \"tooth\": \"42\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"43\": {\"notes\": [], \"tooth\": \"43\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"44\": {\"notes\": [], \"tooth\": \"44\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"45\": {\"notes\": [], \"tooth\": \"45\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"46\": {\"notes\": [], \"tooth\": \"46\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"47\": {\"notes\": [], \"tooth\": \"47\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"48\": {\"notes\": [], \"tooth\": \"48\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}}, \"toothProcedureSummary\": [\"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Chụp X-quang quanh chóp (Periapical) (bác sĩ huytest1)\"]}}','TREATMENT_SUMMARY','285e3d67024eb64e24d52ea97bf93e369e1ff08bbdc7ac7b9631b48e4940aa82','SUMMARY',30,1,'Tổng kết bệnh án ngoại trú',1),(4,'{\"manual\": {}, \"source\": {\"visit\": {\"notes\": null, \"status\": \"WAITING_PAYMENT\", \"visitId\": 21, \"checkInAt\": \"2026-11-08T22:32:51\", \"visitCode\": \"V890BCB349F324BC4\", \"visitType\": \"APPOINTMENT\", \"branchCode\": \"CN01\", \"branchName\": \"Cơ sở Quận 1\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": null, \"doctorLicense\": \"bác sĩ lâm sàng\", \"initialSymptoms\": \"1\"}, \"xrays\": [], \"photos\": [], \"patient\": {\"age\": 7, \"dob\": \"2018-11-23\", \"gender\": \"Nam\", \"address\": \"hòa lạc\", \"fullName\": \"Huy Hoang Quang\", \"profileId\": 14, \"patientCode\": \"BNC84AA3F701AC4AC1\", \"phoneNumber\": \"01111111111\", \"guardianName\": \"patient1\", \"hasAllergies\": false, \"idCardNumber\": \"012004001234\", \"guardianPhone\": \"01111111111\", \"allergyDetails\": \"\", \"guardianRelationship\": \"con\", \"hasUnderlyingDisease\": false, \"cardiovascularDetails\": null, \"healthInsuranceNumber\": null, \"hasCardiovascularDisease\": false, \"underlyingDiseaseDetails\": null}, \"clinical\": {\"examTime\": \"2026-11-08T22:32:51\", \"odontogram\": null, \"vitalSigns\": null, \"extraoralExam\": \"NORMAL\", \"intraoralExam\": \"MEDIUM\", \"chiefComplaint\": \"1\", \"historyIllness\": null, \"periodontalStatus\": \"HEALTHY\", \"summaryAssessment\": null}, \"diagnoses\": [{\"type\": \"MAIN\", \"notes\": null, \"icd10Code\": \"K01.1\", \"diagnosisId\": 9, \"toothNumbers\": \"41, 42, 43, 44, 45, 46, 47, 48\", \"diagnosisText\": \"Răng khôn mọc kẹt / mọc ngầm\", \"diseaseNameEn\": \"Impacted teeth\", \"diseaseNameVi\": \"Răng khôn mọc kẹt / mọc ngầm\"}], \"laboOrders\": [], \"vitalSigns\": {\"pulse\": \"\", \"weight\": \"\", \"temperature\": \"\", \"bloodPressure\": \"\", \"respiratoryRate\": \"\"}, \"visitHistory\": [], \"prescriptions\": [{\"items\": [{\"unit\": \"Viên\", \"dosage\": \"Theo chỉ dẫn\", \"drugName\": \"Rodogyl\", \"quantity\": 20.0, \"unitPrice\": 7000.0, \"durationDays\": 5, \"activeIngredient\": \"\", \"usageInstruction\": \"Ngày uống 2 lần, mỗi lần 2 viên trong bữa ăn\"}, {\"unit\": \"Chai\", \"dosage\": \"Theo chỉ dẫn\", \"drugName\": \"Nước súc miệng Kin Gingival 0.12%\", \"quantity\": 1.0, \"unitPrice\": 130000.0, \"durationDays\": 5, \"activeIngredient\": \"\", \"usageInstruction\": \"Súc miệng ngày 2 lần sau đánh răng sáng và tối\"}], \"status\": \"PENDING\", \"doctorName\": \"bác sĩ huytest1\", \"adviceNotes\": \"Dùng chỉ tơ nha khoa sau mỗi bữa ăn. Chải răng đúng góc 45 độ dọc thân răng. Uống thuốc đều đặn đủ liệu trình.\", \"followupDate\": \"2026-11-22\", \"diagnosisText\": \"K01.1 - Răng khôn mọc kẹt / mọc ngầm\", \"prescriptionCode\": \"DT2282280\"}], \"treatmentPlans\": [{\"code\": \"KHDT52265896\", \"name\": \"Kế hoạch điều trị: Mẫu Trám răng sâu phục hồi Composite (R-41,42,43,44,45,46,47,48)\", \"notes\": \"[Chẩn đoán: [K01.1] Răng khôn mọc kẹt / mọc ngầm (R-41, R-42, R-43, R-44, R-45, R-46, R-47, R-48)] | Lập phác đồ theo chẩn đoán chuyên môn\", \"stages\": [{\"name\": \"[CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite\", \"status\": \"COMPLETED\", \"expectedEndDate\": \"2026-11-08\"}, {\"name\": \"[CĐ #1] Giai đoạn 2\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 3\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 4\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 5\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 6\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}], \"status\": \"IN_PROGRESS\"}], \"intervenedTeeth\": [\"41\", \"42\", \"43\", \"44\", \"45\", \"46\", \"47\", \"48\"], \"toothProcedures\": [{\"price\": 100000.0, \"tooth\": \"41\", \"status\": \"COMPLETED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:19\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}, {\"price\": 200000.0, \"tooth\": \"41\", \"status\": \"COMPLETED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:19\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}, {\"price\": 100000.0, \"tooth\": \"41\", \"status\": \"CANCELLED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:12\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}, {\"price\": 200000.0, \"tooth\": \"41\", \"status\": \"CANCELLED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:12\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}], \"treatmentSummary\": \"Đã thực hiện: Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Chụp X-quang quanh chóp (Periapical) (R: Toàn hàm). Hẹn tái khám ngày: 22/11/2026.\", \"performedServices\": [{\"status\": \"COMPLETED\", \"quantity\": 1.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 100000.0, \"completedAt\": \"2026-11-08T22:38:19\", \"performedId\": 57, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: nhổ răng số 1 ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"COMPLETED\", \"quantity\": 2.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 200000.0, \"completedAt\": \"2026-11-08T22:38:19\", \"performedId\": 56, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"CANCELLED\", \"quantity\": 1.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 100000.0, \"completedAt\": \"2026-11-08T22:38:12\", \"performedId\": 55, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: nhổ răng số 1 ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"CANCELLED\", \"quantity\": 2.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 200000.0, \"completedAt\": \"2026-11-08T22:38:12\", \"performedId\": 54, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"COMPLETED\", \"quantity\": 1.0, \"unitPrice\": 50000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 50000.0, \"completedAt\": \"2026-11-08T22:34:08\", \"performedId\": 53, \"serviceCode\": \"CLS-XQ-CHOP\", \"serviceName\": \"Chụp X-quang quanh chóp (Periapical)\", \"toothNumbers\": \"Toàn hàm\", \"clinicalNotes\": \"Chỉ định cận lâm sàng [CĐ3308]: Chụp X-quang quanh chóp (Periapical) - Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường\", \"discountAmount\": 0.0}], \"toothInterventions\": {\"41\": {\"notes\": [], \"tooth\": \"41\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": [\"Xét nghiệm máu đông (PT/APTT/INR)\"]}, \"42\": {\"notes\": [], \"tooth\": \"42\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"43\": {\"notes\": [], \"tooth\": \"43\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"44\": {\"notes\": [], \"tooth\": \"44\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"45\": {\"notes\": [], \"tooth\": \"45\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"46\": {\"notes\": [], \"tooth\": \"46\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"47\": {\"notes\": [], \"tooth\": \"47\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"48\": {\"notes\": [], \"tooth\": \"48\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}}, \"toothProcedureSummary\": [\"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Chụp X-quang quanh chóp (Periapical) (bác sĩ huytest1)\"]}}','ATTACHMENT_INDEX','1909634a5648e780f241ab508a01210d55ff6108fd1715252189ac6dc2af5c82','ATTACHMENT_INDEX',40,1,'Danh mục tài liệu đính kèm',1),(5,'{\"manual\": {}, \"source\": {\"visit\": {\"notes\": null, \"status\": \"WAITING_PAYMENT\", \"visitId\": 21, \"checkInAt\": \"2026-11-08T22:32:51\", \"visitCode\": \"V890BCB349F324BC4\", \"visitType\": \"APPOINTMENT\", \"branchCode\": \"CN01\", \"branchName\": \"Cơ sở Quận 1\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": null, \"doctorLicense\": \"bác sĩ lâm sàng\", \"initialSymptoms\": \"1\"}, \"xrays\": [], \"photos\": [], \"patient\": {\"age\": 7, \"dob\": \"2018-11-23\", \"gender\": \"Nam\", \"address\": \"hòa lạc\", \"fullName\": \"Huy Hoang Quang\", \"profileId\": 14, \"patientCode\": \"BNC84AA3F701AC4AC1\", \"phoneNumber\": \"01111111111\", \"guardianName\": \"patient1\", \"hasAllergies\": false, \"idCardNumber\": \"012004001234\", \"guardianPhone\": \"01111111111\", \"allergyDetails\": \"\", \"guardianRelationship\": \"con\", \"hasUnderlyingDisease\": false, \"cardiovascularDetails\": null, \"healthInsuranceNumber\": null, \"hasCardiovascularDisease\": false, \"underlyingDiseaseDetails\": null}, \"clinical\": {\"examTime\": \"2026-11-08T22:32:51\", \"odontogram\": null, \"vitalSigns\": null, \"extraoralExam\": \"NORMAL\", \"intraoralExam\": \"MEDIUM\", \"chiefComplaint\": \"1\", \"historyIllness\": null, \"periodontalStatus\": \"HEALTHY\", \"summaryAssessment\": null}, \"diagnoses\": [{\"type\": \"MAIN\", \"notes\": null, \"icd10Code\": \"K01.1\", \"diagnosisId\": 9, \"toothNumbers\": \"41, 42, 43, 44, 45, 46, 47, 48\", \"diagnosisText\": \"Răng khôn mọc kẹt / mọc ngầm\", \"diseaseNameEn\": \"Impacted teeth\", \"diseaseNameVi\": \"Răng khôn mọc kẹt / mọc ngầm\"}], \"laboOrders\": [], \"vitalSigns\": {\"pulse\": \"\", \"weight\": \"\", \"temperature\": \"\", \"bloodPressure\": \"\", \"respiratoryRate\": \"\"}, \"visitHistory\": [], \"prescriptions\": [{\"items\": [{\"unit\": \"Viên\", \"dosage\": \"Theo chỉ dẫn\", \"drugName\": \"Rodogyl\", \"quantity\": 20.0, \"unitPrice\": 7000.0, \"durationDays\": 5, \"activeIngredient\": \"\", \"usageInstruction\": \"Ngày uống 2 lần, mỗi lần 2 viên trong bữa ăn\"}, {\"unit\": \"Chai\", \"dosage\": \"Theo chỉ dẫn\", \"drugName\": \"Nước súc miệng Kin Gingival 0.12%\", \"quantity\": 1.0, \"unitPrice\": 130000.0, \"durationDays\": 5, \"activeIngredient\": \"\", \"usageInstruction\": \"Súc miệng ngày 2 lần sau đánh răng sáng và tối\"}], \"status\": \"PENDING\", \"doctorName\": \"bác sĩ huytest1\", \"adviceNotes\": \"Dùng chỉ tơ nha khoa sau mỗi bữa ăn. Chải răng đúng góc 45 độ dọc thân răng. Uống thuốc đều đặn đủ liệu trình.\", \"followupDate\": \"2026-11-22\", \"diagnosisText\": \"K01.1 - Răng khôn mọc kẹt / mọc ngầm\", \"prescriptionCode\": \"DT2282280\"}], \"treatmentPlans\": [{\"code\": \"KHDT52265896\", \"name\": \"Kế hoạch điều trị: Mẫu Trám răng sâu phục hồi Composite (R-41,42,43,44,45,46,47,48)\", \"notes\": \"[Chẩn đoán: [K01.1] Răng khôn mọc kẹt / mọc ngầm (R-41, R-42, R-43, R-44, R-45, R-46, R-47, R-48)] | Lập phác đồ theo chẩn đoán chuyên môn\", \"stages\": [{\"name\": \"[CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite\", \"status\": \"COMPLETED\", \"expectedEndDate\": \"2026-11-08\"}, {\"name\": \"[CĐ #1] Giai đoạn 2\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 3\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 4\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 5\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 6\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}], \"status\": \"IN_PROGRESS\"}], \"intervenedTeeth\": [\"41\", \"42\", \"43\", \"44\", \"45\", \"46\", \"47\", \"48\"], \"toothProcedures\": [{\"price\": 100000.0, \"tooth\": \"41\", \"status\": \"COMPLETED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:19\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}, {\"price\": 200000.0, \"tooth\": \"41\", \"status\": \"COMPLETED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:19\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}, {\"price\": 100000.0, \"tooth\": \"41\", \"status\": \"CANCELLED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:12\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}, {\"price\": 200000.0, \"tooth\": \"41\", \"status\": \"CANCELLED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:12\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}], \"treatmentSummary\": \"Đã thực hiện: Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Chụp X-quang quanh chóp (Periapical) (R: Toàn hàm). Hẹn tái khám ngày: 22/11/2026.\", \"performedServices\": [{\"status\": \"COMPLETED\", \"quantity\": 1.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 100000.0, \"completedAt\": \"2026-11-08T22:38:19\", \"performedId\": 57, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: nhổ răng số 1 ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"COMPLETED\", \"quantity\": 2.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 200000.0, \"completedAt\": \"2026-11-08T22:38:19\", \"performedId\": 56, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"CANCELLED\", \"quantity\": 1.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 100000.0, \"completedAt\": \"2026-11-08T22:38:12\", \"performedId\": 55, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: nhổ răng số 1 ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"CANCELLED\", \"quantity\": 2.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 200000.0, \"completedAt\": \"2026-11-08T22:38:12\", \"performedId\": 54, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"COMPLETED\", \"quantity\": 1.0, \"unitPrice\": 50000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 50000.0, \"completedAt\": \"2026-11-08T22:34:08\", \"performedId\": 53, \"serviceCode\": \"CLS-XQ-CHOP\", \"serviceName\": \"Chụp X-quang quanh chóp (Periapical)\", \"toothNumbers\": \"Toàn hàm\", \"clinicalNotes\": \"Chỉ định cận lâm sàng [CĐ3308]: Chụp X-quang quanh chóp (Periapical) - Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường\", \"discountAmount\": 0.0}], \"toothInterventions\": {\"41\": {\"notes\": [], \"tooth\": \"41\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": [\"Xét nghiệm máu đông (PT/APTT/INR)\"]}, \"42\": {\"notes\": [], \"tooth\": \"42\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"43\": {\"notes\": [], \"tooth\": \"43\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"44\": {\"notes\": [], \"tooth\": \"44\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"45\": {\"notes\": [], \"tooth\": \"45\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"46\": {\"notes\": [], \"tooth\": \"46\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"47\": {\"notes\": [], \"tooth\": \"47\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"48\": {\"notes\": [], \"tooth\": \"48\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}}, \"toothProcedureSummary\": [\"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Chụp X-quang quanh chóp (Periapical) (bác sĩ huytest1)\"]}}','VERIFICATION','d1b64ee266cdd41e3e08cfa857e5fedec6280a7e8fee59912d411707d1f51627','VERIFICATION',50,1,'Thông tin xác thực hồ sơ',1);
/*!40000 ALTER TABLE `emr_documents` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `emr_record_versions`
--

DROP TABLE IF EXISTS `emr_record_versions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `emr_record_versions` (
  `version_id` bigint NOT NULL AUTO_INCREMENT,
  `amendment_reason` varchar(500) DEFAULT NULL,
  `content_hash` varchar(64) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `locked_at` datetime(6) DEFAULT NULL,
  `signed_at` datetime(6) DEFAULT NULL,
  `status` enum('DRAFT','LOCKED','READY_TO_LOCK','SIGNED','SUPERSEDED') NOT NULL,
  `template_code` varchar(50) NOT NULL,
  `template_version` int NOT NULL,
  `version_no` int NOT NULL,
  `created_by` bigint DEFAULT NULL,
  `record_id` bigint NOT NULL,
  PRIMARY KEY (`version_id`),
  UNIQUE KEY `uk_emr_record_version` (`record_id`,`version_no`),
  KEY `FKri1wnvc654g9fixemjtgienfa` (`created_by`),
  CONSTRAINT `FK1jj7frj33l0krr4llerso21lq` FOREIGN KEY (`record_id`) REFERENCES `emr_records` (`record_id`),
  CONSTRAINT `FKri1wnvc654g9fixemjtgienfa` FOREIGN KEY (`created_by`) REFERENCES `users` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `emr_record_versions`
--

LOCK TABLES `emr_record_versions` WRITE;
/*!40000 ALTER TABLE `emr_record_versions` DISABLE KEYS */;
INSERT INTO `emr_record_versions` VALUES (1,NULL,NULL,'2026-11-08 22:38:41.670486',NULL,NULL,'DRAFT','OUTPATIENT_DENTAL',1,1,4,1);
/*!40000 ALTER TABLE `emr_record_versions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `emr_records`
--

DROP TABLE IF EXISTS `emr_records`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `emr_records` (
  `record_id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `current_version_no` int NOT NULL,
  `record_code` varchar(40) NOT NULL,
  `row_version` bigint NOT NULL,
  `status` enum('AMENDMENT_DRAFT','DOCTOR_SIGNATURE_PENDING','DRAFT','PATIENT_SIGNATURE_PENDING','READY_TO_LOCK','SIGNED') NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `branch_id` bigint NOT NULL,
  `created_by` bigint DEFAULT NULL,
  `profile_id` bigint NOT NULL,
  `visit_id` bigint NOT NULL,
  PRIMARY KEY (`record_id`),
  UNIQUE KEY `uk_emr_record_code` (`record_code`),
  UNIQUE KEY `uk_emr_record_visit` (`visit_id`),
  KEY `idx_emr_patient_created` (`profile_id`,`created_at`),
  KEY `idx_emr_branch_status` (`branch_id`,`status`),
  KEY `FKo4l6f03nrexth8qu9eugsaufn` (`created_by`),
  CONSTRAINT `FKd0fj3hmd9djd0inpuplq4e4xr` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`),
  CONSTRAINT `FKeq4u5r6votnr86fsgjm9ohrs5` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`),
  CONSTRAINT `FKi4fhiwheun6usnylgqgkkp91q` FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`),
  CONSTRAINT `FKo4l6f03nrexth8qu9eugsaufn` FOREIGN KEY (`created_by`) REFERENCES `users` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `emr_records`
--

LOCK TABLES `emr_records` WRITE;
/*!40000 ALTER TABLE `emr_records` DISABLE KEYS */;
INSERT INTO `emr_records` VALUES (1,'2026-11-08 22:38:41.666482',1,'EMR-20261108-21',0,'DRAFT','2026-11-08 22:38:41.666482',1,4,14,21);
/*!40000 ALTER TABLE `emr_records` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `emr_signatures`
--

DROP TABLE IF EXISTS `emr_signatures`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `emr_signatures` (
  `signature_id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `external_transaction_id` varchar(100) DEFAULT NULL,
  `provider` varchar(40) NOT NULL,
  `signature_hash` varchar(64) NOT NULL,
  `signed_at` datetime(6) DEFAULT NULL,
  `signer_name` varchar(150) NOT NULL,
  `signer_type` enum('DOCTOR','PATIENT') NOT NULL,
  `status` enum('EXPIRED','PENDING','REJECTED','SIGNED') NOT NULL,
  `signer_user_id` bigint DEFAULT NULL,
  `version_id` bigint NOT NULL,
  PRIMARY KEY (`signature_id`),
  KEY `idx_emr_signature_version` (`version_id`),
  KEY `FKg8hldepjb20v9igvhlql1g4b` (`signer_user_id`),
  CONSTRAINT `FKg8hldepjb20v9igvhlql1g4b` FOREIGN KEY (`signer_user_id`) REFERENCES `users` (`user_id`),
  CONSTRAINT `FKiba5d7wg4tcicr77f60o1690b` FOREIGN KEY (`version_id`) REFERENCES `emr_record_versions` (`version_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `emr_signatures`
--

LOCK TABLES `emr_signatures` WRITE;
/*!40000 ALTER TABLE `emr_signatures` DISABLE KEYS */;
/*!40000 ALTER TABLE `emr_signatures` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `emr_source_snapshots`
--

DROP TABLE IF EXISTS `emr_source_snapshots`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `emr_source_snapshots` (
  `snapshot_id` bigint NOT NULL AUTO_INCREMENT,
  `captured_at` datetime(6) NOT NULL,
  `source_hash` varchar(64) NOT NULL,
  `source_json` json NOT NULL,
  `version_id` bigint NOT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  `deleted_by` varchar(100) DEFAULT NULL,
  `is_deleted` bit(1) DEFAULT NULL,
  PRIMARY KEY (`snapshot_id`),
  UNIQUE KEY `UK3iwgrbvp507nfmynvicqxed9g` (`version_id`),
  CONSTRAINT `FKrs3kosfbaklagymln862l1d9e` FOREIGN KEY (`version_id`) REFERENCES `emr_record_versions` (`version_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `emr_source_snapshots`
--

LOCK TABLES `emr_source_snapshots` WRITE;
/*!40000 ALTER TABLE `emr_source_snapshots` DISABLE KEYS */;
INSERT INTO `emr_source_snapshots` VALUES (1,'2026-11-08 22:38:41.732182','984c0319ce163e7a9c5fda3fa91351d55e9f14ec6d2c9bbb63aafc77ab1e7f95','{\"visit\": {\"notes\": null, \"status\": \"WAITING_PAYMENT\", \"visitId\": 21, \"checkInAt\": \"2026-11-08T22:32:51\", \"visitCode\": \"V890BCB349F324BC4\", \"visitType\": \"APPOINTMENT\", \"branchCode\": \"CN01\", \"branchName\": \"Cơ sở Quận 1\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": null, \"doctorLicense\": \"bác sĩ lâm sàng\", \"initialSymptoms\": \"1\"}, \"xrays\": [], \"photos\": [], \"patient\": {\"age\": 7, \"dob\": \"2018-11-23\", \"gender\": \"Nam\", \"address\": \"hòa lạc\", \"fullName\": \"Huy Hoang Quang\", \"profileId\": 14, \"patientCode\": \"BNC84AA3F701AC4AC1\", \"phoneNumber\": \"01111111111\", \"guardianName\": \"patient1\", \"hasAllergies\": false, \"idCardNumber\": \"012004001234\", \"guardianPhone\": \"01111111111\", \"allergyDetails\": \"\", \"guardianRelationship\": \"con\", \"hasUnderlyingDisease\": false, \"cardiovascularDetails\": null, \"healthInsuranceNumber\": null, \"hasCardiovascularDisease\": false, \"underlyingDiseaseDetails\": null}, \"clinical\": {\"examTime\": \"2026-11-08T22:32:51\", \"odontogram\": null, \"vitalSigns\": null, \"extraoralExam\": \"NORMAL\", \"intraoralExam\": \"MEDIUM\", \"chiefComplaint\": \"1\", \"historyIllness\": null, \"periodontalStatus\": \"HEALTHY\", \"summaryAssessment\": null}, \"diagnoses\": [{\"type\": \"MAIN\", \"notes\": null, \"icd10Code\": \"K01.1\", \"diagnosisId\": 9, \"toothNumbers\": \"41, 42, 43, 44, 45, 46, 47, 48\", \"diagnosisText\": \"Răng khôn mọc kẹt / mọc ngầm\", \"diseaseNameEn\": \"Impacted teeth\", \"diseaseNameVi\": \"Răng khôn mọc kẹt / mọc ngầm\"}], \"laboOrders\": [], \"vitalSigns\": {\"pulse\": \"\", \"weight\": \"\", \"temperature\": \"\", \"bloodPressure\": \"\", \"respiratoryRate\": \"\"}, \"visitHistory\": [], \"prescriptions\": [{\"items\": [{\"unit\": \"Viên\", \"dosage\": \"Theo chỉ dẫn\", \"drugName\": \"Rodogyl\", \"quantity\": 20.0, \"unitPrice\": 7000.0, \"durationDays\": 5, \"activeIngredient\": \"\", \"usageInstruction\": \"Ngày uống 2 lần, mỗi lần 2 viên trong bữa ăn\"}, {\"unit\": \"Chai\", \"dosage\": \"Theo chỉ dẫn\", \"drugName\": \"Nước súc miệng Kin Gingival 0.12%\", \"quantity\": 1.0, \"unitPrice\": 130000.0, \"durationDays\": 5, \"activeIngredient\": \"\", \"usageInstruction\": \"Súc miệng ngày 2 lần sau đánh răng sáng và tối\"}], \"status\": \"PENDING\", \"doctorName\": \"bác sĩ huytest1\", \"adviceNotes\": \"Dùng chỉ tơ nha khoa sau mỗi bữa ăn. Chải răng đúng góc 45 độ dọc thân răng. Uống thuốc đều đặn đủ liệu trình.\", \"followupDate\": \"2026-11-22\", \"diagnosisText\": \"K01.1 - Răng khôn mọc kẹt / mọc ngầm\", \"prescriptionCode\": \"DT2282280\"}], \"treatmentPlans\": [{\"code\": \"KHDT52265896\", \"name\": \"Kế hoạch điều trị: Mẫu Trám răng sâu phục hồi Composite (R-41,42,43,44,45,46,47,48)\", \"notes\": \"[Chẩn đoán: [K01.1] Răng khôn mọc kẹt / mọc ngầm (R-41, R-42, R-43, R-44, R-45, R-46, R-47, R-48)] | Lập phác đồ theo chẩn đoán chuyên môn\", \"stages\": [{\"name\": \"[CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite\", \"status\": \"COMPLETED\", \"expectedEndDate\": \"2026-11-08\"}, {\"name\": \"[CĐ #1] Giai đoạn 2\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 3\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 4\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 5\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}, {\"name\": \"[CĐ #1] Giai đoạn 6\", \"status\": \"PENDING\", \"expectedEndDate\": \"2026-11-15\"}], \"status\": \"IN_PROGRESS\"}], \"intervenedTeeth\": [\"41\", \"42\", \"43\", \"44\", \"45\", \"46\", \"47\", \"48\"], \"toothProcedures\": [{\"price\": 100000.0, \"tooth\": \"41\", \"status\": \"COMPLETED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:19\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}, {\"price\": 200000.0, \"tooth\": \"41\", \"status\": \"COMPLETED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:19\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}, {\"price\": 100000.0, \"tooth\": \"41\", \"status\": \"CANCELLED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:12\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}, {\"price\": 200000.0, \"tooth\": \"41\", \"status\": \"CANCELLED\", \"doctorName\": \"bác sĩ huytest1\", \"completedAt\": \"2026-11-08T22:38:12\", \"procedureName\": \"Xét nghiệm máu đông (PT/APTT/INR)\"}], \"treatmentSummary\": \"Đã thực hiện: Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Xét nghiệm máu đông (PT/APTT/INR) (R: Toàn hàm, 41), Chụp X-quang quanh chóp (Periapical) (R: Toàn hàm). Hẹn tái khám ngày: 22/11/2026.\", \"performedServices\": [{\"status\": \"COMPLETED\", \"quantity\": 1.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 100000.0, \"completedAt\": \"2026-11-08T22:38:19\", \"performedId\": 57, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: nhổ răng số 1 ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"COMPLETED\", \"quantity\": 2.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 200000.0, \"completedAt\": \"2026-11-08T22:38:19\", \"performedId\": 56, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"CANCELLED\", \"quantity\": 1.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 100000.0, \"completedAt\": \"2026-11-08T22:38:12\", \"performedId\": 55, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: nhổ răng số 1 ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"CANCELLED\", \"quantity\": 2.0, \"unitPrice\": 100000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 200000.0, \"completedAt\": \"2026-11-08T22:38:12\", \"performedId\": 54, \"serviceCode\": \"CLS-XN-MAU\", \"serviceName\": \"Xét nghiệm máu đông (PT/APTT/INR)\", \"toothNumbers\": \"Toàn hàm, 41\", \"clinicalNotes\": \"Từ KHDT: Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)\", \"discountAmount\": 0.0}, {\"status\": \"COMPLETED\", \"quantity\": 1.0, \"unitPrice\": 50000.0, \"doctorName\": \"bác sĩ huytest1\", \"finalPrice\": 50000.0, \"completedAt\": \"2026-11-08T22:34:08\", \"performedId\": 53, \"serviceCode\": \"CLS-XQ-CHOP\", \"serviceName\": \"Chụp X-quang quanh chóp (Periapical)\", \"toothNumbers\": \"Toàn hàm\", \"clinicalNotes\": \"Chỉ định cận lâm sàng [CĐ3308]: Chụp X-quang quanh chóp (Periapical) - Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường\", \"discountAmount\": 0.0}], \"toothInterventions\": {\"41\": {\"notes\": [], \"tooth\": \"41\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": [\"Xét nghiệm máu đông (PT/APTT/INR)\"]}, \"42\": {\"notes\": [], \"tooth\": \"42\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"43\": {\"notes\": [], \"tooth\": \"43\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"44\": {\"notes\": [], \"tooth\": \"44\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"45\": {\"notes\": [], \"tooth\": \"45\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"46\": {\"notes\": [], \"tooth\": \"46\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"47\": {\"notes\": [], \"tooth\": \"47\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}, \"48\": {\"notes\": [], \"tooth\": \"48\", \"diagnoses\": [\"Răng khôn mọc kẹt / mọc ngầm (K01.1)\"], \"procedures\": []}}, \"toothProcedureSummary\": [\"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Răng 41: Xét nghiệm máu đông (PT/APTT/INR) (bác sĩ huytest1)\", \"Chụp X-quang quanh chóp (Periapical) (bác sĩ huytest1)\"]}',1,NULL,NULL,_binary '\0');
/*!40000 ALTER TABLE `emr_source_snapshots` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `equipment_transfer_logs`
--

DROP TABLE IF EXISTS `equipment_transfer_logs`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `equipment_transfer_logs` (
  `transfer_id` bigint NOT NULL AUTO_INCREMENT,
  `effective_from` datetime(6) NOT NULL,
  `from_branch_id` bigint NOT NULL,
  `from_room_id` bigint DEFAULT NULL,
  `reason` varchar(255) NOT NULL,
  `to_branch_id` bigint NOT NULL,
  `to_room_id` bigint DEFAULT NULL,
  `transfer_type` enum('BRANCH_TRANSFER','ROOM_REASSIGNMENT') NOT NULL,
  `transferred_at` datetime(6) NOT NULL,
  `transferred_by` bigint NOT NULL,
  `equipment_id` bigint NOT NULL,
  PRIMARY KEY (`transfer_id`),
  KEY `idx_equip_transfer_equip` (`equipment_id`,`transferred_at`),
  CONSTRAINT `FK7qnlaraqft57wclku7ewxo88b` FOREIGN KEY (`equipment_id`) REFERENCES `clinic_equipments` (`equipment_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `equipment_transfer_logs`
--

LOCK TABLES `equipment_transfer_logs` WRITE;
/*!40000 ALTER TABLE `equipment_transfer_logs` DISABLE KEYS */;
/*!40000 ALTER TABLE `equipment_transfer_logs` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `examination_diagnoses`
--

DROP TABLE IF EXISTS `examination_diagnoses`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `examination_diagnoses` (
  `diagnosis_id` bigint NOT NULL AUTO_INCREMENT,
  `exam_id` bigint NOT NULL,
  `visit_id` bigint NOT NULL,
  `icd10_code` varchar(20) DEFAULT NULL,
  `diagnosis_text` varchar(255) NOT NULL,
  `diagnosis_type` enum('DIFFERENTIAL','MAIN','SECONDARY') NOT NULL,
  `tooth_numbers` varchar(100) DEFAULT NULL COMMENT 'Vị trí răng theo FDI: 11, 21, 36...',
  `notes` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`diagnosis_id`),
  KEY `fk_ed_exam` (`exam_id`),
  KEY `fk_ed_visit` (`visit_id`),
  KEY `fk_ed_icd10` (`icd10_code`),
  CONSTRAINT `fk_ed_exam` FOREIGN KEY (`exam_id`) REFERENCES `clinical_examinations` (`exam_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_ed_icd10` FOREIGN KEY (`icd10_code`) REFERENCES `icd10_diseases` (`icd10_code`) ON DELETE SET NULL,
  CONSTRAINT `fk_ed_visit` FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=45 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Chẩn đoán mã bệnh theo lượt khám';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `examination_diagnoses`
--

LOCK TABLES `examination_diagnoses` WRITE;
/*!40000 ALTER TABLE `examination_diagnoses` DISABLE KEYS */;
INSERT INTO `examination_diagnoses` VALUES (1,1,1,'K06.1','testICD','SECONDARY','',''),(2,1,1,'K05.3','Viêm nha chu mạn tính','SECONDARY','',''),(3,1,1,'K04.1','Hoại tử tủy răng','MAIN','',''),(4,2,15,'K01.1','Răng khôn mọc kẹt / mọc ngầm','MAIN','11, 12, 13, 14, 15, 16, 17, 18, 21, 22, 23, 24, 25, 26, 27, 28',NULL),(5,3,16,'K05.1','Viêm nướu mạn tính','SECONDARY','11, 12, 13, 14, 15, 16, 17, 18, 21, 22, 23, 24, 25, 26, 27, 28',NULL),(6,3,16,'K04.1','Hoại tử tủy răng','MAIN','11, 12, 13, 14, 15, 16, 17, 18',NULL),(7,4,17,'K01.1','Răng khôn mọc kẹt / mọc ngầm','MAIN','18',NULL),(8,6,19,'K02.1','Sâu ngà răng','MAIN','14',NULL),(9,8,21,'K01.1','Răng khôn mọc kẹt / mọc ngầm','MAIN','41, 42, 43, 44, 45, 46, 47, 48',NULL),(10,5,18,'K04.7','Áp xe quanh chóp răng không có lỗ rò','MAIN','17, 18',NULL),(11,9,22,'K01.1','Răng khôn mọc kẹt / mọc ngầm','MAIN','18, 28, 38, 48',NULL),(12,10,23,'K01.1','Răng khôn hàm dưới phải R48 mọc lệch gây viêm lợi trùm','MAIN','48','Đã tiểu phẫu nhổ R48 bằng máy Piezotome'),(13,7,20,'K02.0','Răng khôn mọc kẹt / mọc ngầm','MAIN','11, 12, 13, 14, 15, 16, 17, 18',NULL),(16,18,36,'K01.1','Răng khôn mọc kẹt / mọc ngầm','MAIN','18',NULL),(17,21,39,'K02.0','Sâu men răng','MAIN',NULL,NULL),(32,32,50,'K02.1','Mất mô cứng thân răng R16 sau điều trị nội nha (chỉ định mão sứ)','MAIN','16','Đã mài cùi & gửi Labo'),(33,33,51,'K04.0','Viêm tủy không hồi phục răng hàm dưới trái R36','MAIN','36','Áp dụng Combo Tủy + Sứ'),(34,34,52,'K01.1','Răng khôn hàm dưới phải R48 mọc lệch ngang 90° sát ống thần kinh','MAIN','48','Tiểu phẫu nhổ R48'),(35,35,53,'K07.3','Răng chen chúc, sai lệch vị trí cần chỉnh nha toàn hàm','MAIN','Toàn hàm','Kế hoạch niềng răng 4 bước'),(39,44,62,'K02.1','Sâu ngà răng hàm dưới phải kèm cao răng độ II','MAIN','46','Đau ê khi ăn lạnh, cần lấy cao răng và trám Composite'),(40,45,63,'K04.0','Viêm tủy răng tiền hàm trên trái (răng 25)','MAIN','25','Sâu vỡ lớn mặt gần răng 25 lộ sừng tủy'),(41,46,64,'K02.0','Sâu men răng mặt nhai răng 16','MAIN','16','Lỗ sâu men mặt nhai, chưa ảnh hưởng tủy'),(42,47,65,'K05.1','Viêm nướu mạn tính do mảng bám cao răng','MAIN','','Chảy máu nướu khi chải răng, nhiều cao răng vùng răng cửa dưới'),(43,48,66,'K04.0','Viêm tủy không hồi phục răng 36','MAIN','36','Đau tự phát về đêm, gõ dọc đau nhẹ'),(44,43,61,'K01.1','Răng khôn mọc kẹt / mọc ngầm','MAIN','18',NULL);
/*!40000 ALTER TABLE `examination_diagnoses` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `flyway_schema_history`
--

DROP TABLE IF EXISTS `flyway_schema_history`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `flyway_schema_history` (
  `installed_rank` int NOT NULL,
  `version` varchar(50) DEFAULT NULL,
  `description` varchar(200) NOT NULL,
  `type` varchar(20) NOT NULL,
  `script` varchar(1000) NOT NULL,
  `checksum` int DEFAULT NULL,
  `installed_by` varchar(100) NOT NULL,
  `installed_on` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `execution_time` int NOT NULL,
  `success` tinyint(1) NOT NULL,
  PRIMARY KEY (`installed_rank`),
  KEY `flyway_schema_history_s_idx` (`success`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `flyway_schema_history`
--

LOCK TABLES `flyway_schema_history` WRITE;
/*!40000 ALTER TABLE `flyway_schema_history` DISABLE KEYS */;
INSERT INTO `flyway_schema_history` VALUES (1,'0','<< Flyway Baseline >>','BASELINE','<< Flyway Baseline >>',NULL,'root','2026-11-04 16:32:29',0,1),(2,'100','branch bank accounts ft22','SQL','V100__branch_bank_accounts_ft22.sql',-1153329073,'root','2026-11-04 16:32:29',60,1),(3,'101','payment allocations and itemized tracking','SQL','V101__payment_allocations_and_itemized_tracking.sql',2102922781,'root','2026-11-04 16:32:29',17,1),(4,'102','account custom permissions','SQL','V102__account_custom_permissions.sql',805123388,'root','2026-11-04 16:32:29',13,1),(5,'103','separate medicine and service invoices','SQL','V103__separate_medicine_and_service_invoices.sql',637365424,'root','2026-11-04 16:32:30',22,1),(6,'104','appointment slot duration','SQL','V104__appointment_slot_duration.sql',-1432432293,'root','2026-11-04 16:32:30',45,1),(7,'105','system appointment history actor','SQL','V105__system_appointment_history_actor.sql',-645806897,'root','2026-11-04 16:32:30',42,1),(8,'106','queue pause resume order','SQL','V106__queue_pause_resume_order.sql',-592696540,'root','2026-11-04 16:32:30',7,1),(9,'107','doctor cover grants','SQL','V107__doctor_cover_grants.sql',1882928756,'root','2026-11-04 16:32:30',16,0);
/*!40000 ALTER TABLE `flyway_schema_history` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `icd10_diseases`
--

DROP TABLE IF EXISTS `icd10_diseases`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `icd10_diseases` (
  `icd10_id` bigint NOT NULL AUTO_INCREMENT,
  `icd10_code` varchar(20) NOT NULL,
  `disease_name_vi` varchar(255) NOT NULL,
  `disease_name_en` varchar(255) DEFAULT NULL,
  `is_dental_common` tinyint(1) NOT NULL DEFAULT '0',
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`icd10_id`),
  UNIQUE KEY `uk_icd10_code` (`icd10_code`)
) ENGINE=InnoDB AUTO_INCREMENT=17 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `icd10_diseases`
--

LOCK TABLES `icd10_diseases` WRITE;
/*!40000 ALTER TABLE `icd10_diseases` DISABLE KEYS */;
INSERT INTO `icd10_diseases` VALUES (1,'K02.1','Sâu ngà răng','Caries of dentine',1,1),(2,'K02.0','Sâu men răng','Caries limited to enamel',1,1),(3,'K04.0','Viêm tủy răng','Pulpitis',1,1),(4,'K04.1','Hoại tử tủy răng','Necrosis of pulp',1,1),(5,'K04.7','Áp xe quanh chóp răng không có lỗ rò','Periapical abscess without sinus',1,1),(6,'K05.0','Viêm nướu cấp tính','Acute gingivitis',1,1),(7,'K05.1','Viêm nướu mạn tính','Chronic gingivitis',1,1),(8,'K05.3','Viêm nha chu mạn tính','Chronic periodontitis',1,1),(10,'K01.1','Răng khôn mọc kẹt / mọc ngầm','Impacted teeth',1,1),(13,'K06.1','testICD','testICD',1,1),(15,'KO7.0','chỉnh nha','chỉnh nha',1,1),(16,'K07.3','Răng mọc lệch vị trí (Chen chúc, thưa, xoay trục)','Anomalies of tooth position',1,1);
/*!40000 ALTER TABLE `icd10_diseases` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `invoice_audit_logs`
--

DROP TABLE IF EXISTS `invoice_audit_logs`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `invoice_audit_logs` (
  `log_id` bigint NOT NULL AUTO_INCREMENT,
  `action_type` varchar(50) NOT NULL,
  `details` text,
  `new_paid_amount` decimal(15,2) DEFAULT NULL,
  `new_total_amount` decimal(15,2) DEFAULT NULL,
  `old_discount_amount` decimal(15,2) DEFAULT NULL,
  `new_discount_amount` decimal(15,2) DEFAULT NULL,
  `old_paid_amount` decimal(15,2) DEFAULT NULL,
  `old_total_amount` decimal(15,2) DEFAULT NULL,
  `performed_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `reason` varchar(500) DEFAULT NULL,
  `invoice_id` bigint NOT NULL,
  `performed_by` bigint DEFAULT NULL,
  PRIMARY KEY (`log_id`),
  KEY `idx_inv_audit_invoice` (`invoice_id`),
  KEY `idx_inv_audit_date` (`performed_at`),
  KEY `FKslm3seorx35sj9tdcdh4jkb20` (`performed_by`),
  CONSTRAINT `FKfak0ifrcnt8j3cbaxwbx0284g` FOREIGN KEY (`invoice_id`) REFERENCES `invoices` (`invoice_id`),
  CONSTRAINT `FKslm3seorx35sj9tdcdh4jkb20` FOREIGN KEY (`performed_by`) REFERENCES `staff_profiles` (`staff_id`)
) ENGINE=InnoDB AUTO_INCREMENT=84 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `invoice_audit_logs`
--

LOCK TABLES `invoice_audit_logs` WRITE;
/*!40000 ALTER TABLE `invoice_audit_logs` DISABLE KEYS */;
INSERT INTO `invoice_audit_logs` VALUES (6,'CREATE','Tổng tiền dịch vụ: 1000000.0000 đ, Thực thu: 1000000.0000 đ',0.00,1000000.00,NULL,0.00,NULL,NULL,'2026-10-24 14:01:21.454149','Lập hóa đơn mới từ lượt khám VIS-FT21-DEMO-02',3,2),(7,'PAYMENT','Phương thức: CASH, Số tiền: 500000 đ, Nợ còn lại: 500000.00 đ',500000.00,NULL,NULL,NULL,0.00,NULL,'2026-10-24 14:01:59.638991','Thanh toán hóa đơn (TT20261024-78461881)',3,2),(8,'PAYMENT','Phương thức: DEPOSIT_WALLET, Số tiền: 500000 đ, Nợ còn lại: 0 đ',1000000.00,NULL,NULL,NULL,500000.00,NULL,'2026-10-24 14:05:02.532636','Thanh toán hóa đơn (TT20261024-BAE41894)',3,2),(9,'CREATE','Tổng tiền dịch vụ: 410000.0000 đ, Thực thu: 410000.0000 đ',0.00,410000.00,NULL,0.00,NULL,NULL,'2026-10-26 08:48:46.508235','Lập hóa đơn mới từ lượt khám VIS-FT21-DEMO-03',4,2),(10,'PAYMENT','Phương thức: CASH, Số tiền: 200000 đ, Nợ còn lại: 210000.00 đ',200000.00,NULL,NULL,NULL,0.00,NULL,'2026-10-26 09:39:44.114392','Thanh toán hóa đơn (TT20261026-1235C99D)',4,2),(11,'REFUND','Số tiền hoàn: 100000 đ qua CASH. Nợ cập nhật lại: 310000.00 đ',100000.00,NULL,NULL,NULL,200000.00,NULL,'2026-10-26 09:53:42.270753','Hoàn tiền (HT20261026-4E59BB02): 1',4,2),(12,'REFUND','Số tiền hoàn: 100000 đ qua CASH. Nợ cập nhật lại: 410000.00 đ',0.00,NULL,NULL,NULL,100000.00,NULL,'2026-10-26 09:54:11.607094','Hoàn tiền (HT20261026-1214644C): 12',4,2),(13,'PAYMENT','Phương thức: CASH, Số tiền: 210000 đ, Nợ còn lại: 200000.00 đ',210000.00,NULL,NULL,NULL,0.00,NULL,'2026-10-26 09:54:46.798795','Thanh toán hóa đơn (TT20261026-1067CE7B)',4,2),(14,'ADJUST','',210000.00,360000.00,0.00,50000.00,210000.00,410000.00,'2026-10-26 10:02:36.357371','voucher',4,2),(15,'ADJUST','',210000.00,360000.00,50000.00,50000.00,210000.00,360000.00,'2026-10-26 10:09:36.799133','1',4,2),(16,'CREATE','Tổng tiền dịch vụ: 50000.0000 đ, Thực thu: 50000.0000 đ',0.00,50000.00,NULL,0.00,NULL,NULL,'2026-10-26 10:21:19.604740','Lập hóa đơn mới từ lượt khám VIS-FT21-DEMO-03',5,2),(17,'CANCEL','Hóa đơn bị hủy, các ưu đãi và điểm tích lũy được hoàn nguyên an toàn.',0.00,0.00,NULL,NULL,0.00,50000.00,'2026-10-26 10:26:25.997955','nham',5,2),(18,'ADJUST','Tổng hóa đơn: 360000.00 -> 410000.00 đ; Giảm giá: 50000.00 -> 50000.00 đ; Phụ thu: 0.00 -> 50000.00 đ; Nội dung phụ thu cũ: []; Nội dung phụ thu mới: [niềng]; Ghi chú: ',210000.00,410000.00,50000.00,50000.00,210000.00,360000.00,'2026-10-26 11:18:26.532518','nieng them',4,2),(19,'ADJUST','Tổng hóa đơn: 410000.00 -> 460000.00 đ; Giảm giá: 50000.00 -> 0.00 đ; Phụ thu: 50000.00 -> 50000.00 đ; Nội dung phụ thu cũ: [niềng]; Nội dung phụ thu mới: [niềng]; Ghi chú: ',210000.00,460000.00,50000.00,0.00,210000.00,410000.00,'2026-10-26 11:18:39.939644','0',4,2),(20,'PAYMENT','Phương thức: DEPOSIT_WALLET, Số tiền: 250000 đ, Nợ còn lại: 0 đ',460000.00,NULL,NULL,NULL,210000.00,NULL,'2026-10-26 11:19:18.590518','Thanh toán hóa đơn (TT20261026-5D30EF09)',4,2),(21,'CREATE','Tổng tiền dịch vụ: 50000.0000 đ, Thực thu: 0 đ',0.00,0.00,NULL,0.00,NULL,NULL,'2026-10-26 11:20:02.289274','Lập hóa đơn mới từ lượt khám VIS-FT21-DEMO-03',6,2),(22,'ADJUST','Tổng hóa đơn: 0.00 -> 0.00 đ; Giảm giá: 0.00 -> 0.00 đ; Phụ thu: 0.00 -> 10000.00 đ; Nội dung phụ thu cũ: []; Nội dung phụ thu mới: [1]; Ghi chú: ',0.00,0.00,0.00,0.00,0.00,0.00,'2026-10-26 11:27:22.538650','1',6,2),(23,'ADJUST','Tổng hóa đơn: 0.00 -> 139000.00 đ; Giảm giá: 0.00 -> 0.00 đ; Phụ thu: 10000.00 -> 200000.00 đ; Nội dung phụ thu cũ: [1]; Nội dung phụ thu mới: [1]; Ghi chú: ',0.00,139000.00,0.00,0.00,0.00,0.00,'2026-10-26 11:27:39.866767','1',6,2),(24,'PAYMENT','Phương thức: DEPOSIT_WALLET, Số tiền: 139000.00 đ, Nợ còn lại: 0 đ',139000.00,NULL,NULL,NULL,0.00,NULL,'2026-10-26 11:27:50.777322','Thanh toán hóa đơn (TT20261026-E8D733BB)',6,2),(25,'ADJUST','Tổng hóa đơn: 139000.00 -> 239000.00 đ; Giảm giá: 0.00 -> 0.00 đ; Phụ thu: 200000.00 -> 300000.00 đ; Nội dung phụ thu cũ: [1]; Nội dung phụ thu mới: [1]; Ghi chú: ',139000.00,239000.00,0.00,0.00,139000.00,139000.00,'2026-10-26 11:29:36.253697','1',6,2),(26,'ADJUST','Tổng hóa đơn: 239000.00 -> 139000.00 đ; Giảm giá: 0.00 -> 0.00 đ; Phụ thu: 300000.00 -> 200000.00 đ; Nội dung phụ thu cũ: [1]; Nội dung phụ thu mới: [1]; Ghi chú: ',139000.00,139000.00,0.00,0.00,139000.00,239000.00,'2026-10-26 11:31:21.290161','1',6,2),(27,'ADJUST','Tổng hóa đơn: 139000.00 -> 139000.00 đ; Giảm giá: 0.00 -> 0.00 đ; Phụ thu: 200000.00 -> 200000.00 đ; Nội dung phụ thu cũ: [1]; Nội dung phụ thu mới: [1]; Ghi chú: ',139000.00,139000.00,0.00,0.00,139000.00,139000.00,'2026-10-26 11:35:44.048582','2',6,2),(28,'CREATE','Tổng tiền dịch vụ: 200000.0000 đ, Thực thu: 200000.0000 đ',0.00,200000.00,NULL,0.00,NULL,NULL,'2026-10-26 12:50:02.793780','Lập hóa đơn mới từ lượt khám VIS-FT21-DEMO-03',7,3),(29,'CREATE','Tổng tiền dịch vụ: 500000.0000 đ, Thực thu: 150000.0000 đ',0.00,150000.00,NULL,0.00,NULL,NULL,'2026-10-26 12:50:54.988019','Lập hóa đơn mới từ lượt khám VIS-FT21-DEMO-02',8,3),(30,'PAYMENT','Phương thức: CASH, Số tiền: 100000 đ, Nợ còn lại: 100000.00 đ',100000.00,NULL,NULL,NULL,0.00,NULL,'2026-10-28 15:12:55.274756','Thanh toán hóa đơn (TT20261028-C5BDC3D7)',7,3),(31,'CREATE_MEDICINE','Tổng tiền thuốc: 50000.00 đ, Số dòng xuất (theo lô): 2, Mã phiếu xuất kho: PX261028-217E8CDE',0.00,50000.00,NULL,0.00,NULL,NULL,'2026-10-28 23:00:54.478624','Lập hóa đơn thuốc riêng & Xác nhận xuất kho từ đơn thuốc DT8-FD550812',9,2),(32,'CREATE','Tổng tiền dịch vụ: 500000.0000 đ, Thực thu: 500000.0000 đ',0.00,500000.00,NULL,0.00,NULL,NULL,'2026-10-28 23:01:15.273045','Lập hóa đơn mới từ lượt khám VT8-FD550812',10,2),(33,'CREATE','Loại: SERVICE, Dịch vụ: 700000.0000 đ, Thuốc: 0 đ, Thực thu: 690000.00 đ',0.00,690000.00,NULL,0.00,NULL,NULL,'2026-10-29 00:44:23.782324','Lập hóa đơn mới từ lượt khám VIS-FT21-DEMO-03',11,3),(34,'CREATE','Loại: MEDICINE, Dịch vụ: 0 đ, Thuốc: 200000.00 đ, Thực thu: 200000.00 đ',0.00,200000.00,NULL,0.00,NULL,NULL,'2026-10-29 00:48:27.596982','Lập hóa đơn mới từ lượt khám VIS-FT21-DEMO-03',12,3),(35,'CREATE','Loại: MEDICINE, Dịch vụ: 0 đ, Thuốc: 50000.00 đ, Thực thu: 50000.00 đ',0.00,50000.00,NULL,0.00,NULL,NULL,'2026-10-29 10:43:01.588836','Lập hóa đơn mới từ lượt khám VIS-FT21-DEMO-03',13,3),(36,'ADJUST','Tổng hóa đơn: 690000.00 -> 700000.00 đ; Giảm giá: 0.00 -> 0.00 đ; Phụ thu: 0.00 -> 10000.00 đ; Nội dung phụ thu cũ: []; Nội dung phụ thu mới: [mac cai]; Ghi chú: ',0.00,700000.00,0.00,0.00,0.00,690000.00,'2026-10-30 20:05:23.808810','mac cai',11,3),(37,'PAYMENT','Phương thức: CASH, Số tiền: 700000.00 đ, Nợ còn lại: 0 đ',700000.00,NULL,NULL,NULL,0.00,NULL,'2026-11-01 22:53:43.938577','Thanh toán hóa đơn (TT20261101-59CC7BDD)',11,3),(38,'CREATE','Loại: MIXED, Dịch vụ: 160000.0000 đ, Thuốc: 430500.00 đ, Thực thu: 590500.00 đ',0.00,590500.00,NULL,0.00,NULL,NULL,'2026-11-05 13:16:41.931117','Lập hóa đơn mới từ lượt khám VIS10007',14,3),(39,'CANCEL','Hủy hóa đơn tài chính. Giữ nguyên số lượng thuốc đã xuất (boughtQuantity) để bảo vệ đơn thuốc lâm sàng và dữ liệu kho.',0.00,0.00,NULL,NULL,0.00,590500.00,'2026-11-05 13:17:24.529665','nham',14,3),(40,'CREATE','Loại: SERVICE, Dịch vụ: 160000.0000 đ, Thuốc: 0 đ, Thực thu: 160000.00 đ',0.00,160000.00,NULL,0.00,NULL,NULL,'2026-11-05 13:18:30.017614','Lập hóa đơn mới từ lượt khám VIS10007',15,3),(41,'PAYMENT','Phương thức: CASH, Số tiền: 160000 đ, Nợ còn lại: 0 đ',160000.00,NULL,NULL,NULL,0.00,NULL,'2026-11-05 20:52:31.501037','Thanh toán hóa đơn (TT20261105-4F6E83BE)',15,3),(42,'PAYMENT','Phương thức: CASH, Số tiền: 50000 đ, Nợ còn lại: 0 đ',50000.00,NULL,NULL,NULL,0.00,NULL,'2026-11-05 21:54:05.409427','Thanh toán hóa đơn (TT20261105-696883DF)',13,3),(43,'PAYMENT','Phương thức: CASH, Số tiền: 200000 đ, Nợ còn lại: 0 đ',200000.00,NULL,NULL,NULL,0.00,NULL,'2026-11-05 21:54:54.985547','Thanh toán hóa đơn (TT20261105-04DCC86C)',12,3),(44,'CREATE','Loại: SERVICE, Dịch vụ: 1500000.0000 đ, Thuốc: 0 đ, Thực thu: 1500000.00 đ',0.00,1500000.00,NULL,0.00,NULL,NULL,'2026-11-06 20:09:08.035965','Lập hóa đơn mới từ lượt khám VCB2FA649C2EA4CE2',16,3),(45,'PAYMENT','Phương thức: DEPOSIT_WALLET, Số tiền: 1231000 đ, Nợ còn lại: 269000.00 đ',1231000.00,NULL,NULL,NULL,0.00,NULL,'2026-11-06 20:20:39.163655','Thanh toán hóa đơn (TT20261106-25B0D6DA)',16,3),(46,'PAYMENT','Phương thức: DEPOSIT_WALLET, Số tiền: 200000.00 đ, Nợ còn lại: 69000.00 đ',1431000.00,NULL,NULL,NULL,1231000.00,NULL,'2026-11-06 21:02:54.479907','Thanh toán hóa đơn (TT20261106-99468D2C)',16,3),(47,'CREATE','Loại: SERVICE, Dịch vụ: 950000.0000 đ, Thuốc: 0 đ, Thực thu: 950000.00 đ',0.00,950000.00,NULL,0.00,NULL,NULL,'2026-11-08 16:28:44.624331','Lập hóa đơn mới từ lượt khám V45FD012E3DDA4B81',17,3),(48,'PAYMENT','Phương thức: DEPOSIT_WALLET, Số tiền: 950000.00 đ, Nợ còn lại: 0 đ',950000.00,NULL,NULL,NULL,0.00,NULL,'2026-11-08 16:29:21.741040','Thanh toán hóa đơn (TT20261108-57E68FCA)',17,3),(49,'PAYMENT','Phương thức: CASH, Số tiền: 69000 đ, Nợ còn lại: 0 đ',1500000.00,NULL,NULL,NULL,1431000.00,NULL,'2026-11-08 16:33:01.836027','Thanh toán hóa đơn (TT20261108-83E87DD2)',16,3),(50,'CREATE','Loại: SERVICE, Dịch vụ: 210000.0000 đ, Thuốc: 0 đ, Thực thu: 210000.00 đ',0.00,210000.00,NULL,0.00,NULL,NULL,'2026-11-08 22:21:50.130765','Lập hóa đơn mới từ lượt khám VD58FE3BA98314DCC',18,2),(51,'PAYMENT','Phương thức: DEPOSIT_WALLET, Số tiền: 100000.00 đ, Nợ còn lại: 110000.00 đ',100000.00,NULL,NULL,NULL,0.00,NULL,'2026-11-08 22:22:07.564289','Thanh toán hóa đơn (TT20261108-68E14D5C)',18,2),(52,'PAYMENT','Phương thức: POS_CARD, Số tiền: 110000 đ, Nợ còn lại: 0 đ',210000.00,NULL,NULL,NULL,100000.00,NULL,'2026-11-08 22:25:43.611244','Thanh toán hóa đơn (TT20261108-CD54F0EF)',18,2),(53,'CREATE','Loại: MIXED, Dịch vụ: 350000.0000 đ, Thuốc: 270000.00 đ, Thực thu: 620000.00 đ',0.00,620000.00,NULL,0.00,NULL,NULL,'2026-11-08 22:39:19.306220','Lập hóa đơn mới từ lượt khám V890BCB349F324BC4',19,2),(54,'PAYMENT','Phương thức: DEPOSIT_WALLET, Số tiền: 620000.00 đ, Nợ còn lại: 0 đ',620000.00,NULL,NULL,NULL,0.00,NULL,'2026-11-08 22:39:51.759769','Thanh toán hóa đơn (TT20261108-E8C53B2A)',19,2),(55,'CREATE','Loại: SERVICE, Dịch vụ: 420000.0000 đ, Thuốc: 0 đ, Thực thu: 419000.00 đ',0.00,419000.00,NULL,0.00,NULL,NULL,'2026-11-09 16:27:15.618864','Lập hóa đơn mới từ lượt khám V8A3F25AAE8FB4CB0',20,3),(56,'CANCEL','Hóa đơn dịch vụ bị hủy, các ưu đãi và điểm tích lũy được hoàn nguyên an toàn.',0.00,0.00,NULL,NULL,0.00,419000.00,'2026-11-09 16:38:05.733419','nham',20,3),(57,'CREATE','Loại: SERVICE, Dịch vụ: 420000.0000 đ, Thuốc: 0 đ, Thực thu: 420000.00 đ',0.00,420000.00,NULL,0.00,NULL,NULL,'2026-11-09 17:28:26.596386','Lập hóa đơn mới từ lượt khám V8A3F25AAE8FB4CB0',21,3),(58,'CANCEL','Hóa đơn dịch vụ bị hủy, các ưu đãi và điểm tích lũy được hoàn nguyên an toàn.',0.00,0.00,NULL,NULL,0.00,420000.00,'2026-11-09 22:44:30.998589','nham',21,2),(59,'CREATE','Loại: SERVICE, Dịch vụ: 420000.0000 đ, Thuốc: 0 đ, Thực thu: 417000.00 đ',0.00,417000.00,NULL,0.00,NULL,NULL,'2026-11-09 22:54:56.129085','Lập hóa đơn mới từ lượt khám V8A3F25AAE8FB4CB0',22,2),(60,'PAYMENT','Phương thức: DEPOSIT_WALLET, Số tiền: 417000.00 đ, Nợ còn lại: 0 đ',417000.00,NULL,NULL,NULL,0.00,NULL,'2026-11-09 22:55:43.194531','Thanh toán hóa đơn (TT20261109-C6BB4FCE)',22,2),(61,'PAYMENT','Thu qua chuyển khoản PT-SEED-001',1500000.00,2500000.00,0.00,0.00,0.00,2500000.00,'2026-11-12 19:34:06.000000','Ghi nhận thanh toán đợt 1',23,12),(62,'CREATE','Loại: SERVICE, Dịch vụ: 250000.0000 đ, Thuốc: 0 đ, Thực thu: 250000.00 đ',0.00,250000.00,NULL,0.00,NULL,NULL,'2026-11-12 19:42:02.208411','Lập hóa đơn mới từ lượt khám V7DC8448F31804093',24,3),(63,'PAYMENT','Phương thức: CASH, Số tiền: 100000.00 đ, Nợ còn lại: 150000.00 đ',100000.00,NULL,NULL,NULL,0.00,NULL,'2026-11-13 21:14:23.015773','Thanh toán hóa đơn (TT20261113-E5AFB39B)',24,3),(64,'CREATE','Loại: SERVICE, Dịch vụ: 10050000.0000 đ, Thuốc: 0 đ, Thực thu: 10050000.00 đ',0.00,10050000.00,NULL,0.00,NULL,NULL,'2026-11-14 16:26:14.685929','Lập hóa đơn mới từ lượt khám VD309716BE36045FE',25,3),(65,'CANCEL','Hóa đơn dịch vụ bị hủy, các ưu đãi và điểm tích lũy được hoàn nguyên an toàn.',0.00,0.00,NULL,NULL,0.00,10050000.00,'2026-11-14 16:35:14.199862','nham',25,3),(67,'PAYMENT','Phương thức: BANK_TRANSFER, Số tiền: 50000 đ, Nợ còn lại: 0 đ',50000.00,NULL,NULL,NULL,0.00,NULL,'2026-11-19 09:54:17.115211','Thanh toán hóa đơn (TT20261119-14F9D38E)',9,3),(71,'CREATE','Loại: SERVICE, Dịch vụ: 5460000.0000 đ, Thuốc: 0 đ, Thực thu: 5187000.00 đ',0.00,5187000.00,NULL,273000.00,NULL,NULL,'2026-11-19 13:02:24.926304','Lập hóa đơn mới từ lượt khám V7DC8448F31804093',26,3),(72,'CREATE','Loại: SERVICE, Dịch vụ: 350000.0000 đ, Thuốc: 0 đ, Thực thu: 350000.00 đ',0.00,350000.00,NULL,0.00,NULL,NULL,'2026-11-25 23:03:12.566770','Lập hóa đơn mới từ lượt khám VE56DDB6702414CB7',27,3),(73,'PAYMENT','Phương thức: BANK_TRANSFER, Số tiền: 350000 đ, Nợ còn lại: 0 đ',350000.00,NULL,NULL,NULL,0.00,NULL,'2026-11-25 23:03:47.133444','Thanh toán hóa đơn (TT20261125-872E12EC)',27,3),(74,'CREATE','Loại: SERVICE, Dịch vụ: 900000.0000 đ, Thuốc: 0 đ, Thực thu: 900000.00 đ',0.00,900000.00,NULL,0.00,NULL,NULL,'2026-11-28 16:30:40.717234','Lập hóa đơn mới từ lượt khám VIS10048',28,29),(75,'PAYMENT','Phương thức: CASH, Số tiền: 900000.00 đ, Nợ còn lại: 0 đ',900000.00,NULL,NULL,NULL,0.00,NULL,'2026-11-28 16:30:40.853605','Thanh toán hóa đơn (TT20261128-D40FDB7E)',28,29),(76,'CREATE','Loại: SERVICE, Dịch vụ: 600000.0000 đ, Thuốc: 0 đ, Thực thu: 600000.00 đ',0.00,600000.00,NULL,0.00,NULL,NULL,'2026-11-28 16:30:41.018248','Lập hóa đơn mới từ lượt khám VIS10050',29,29),(77,'PAYMENT','Phương thức: BANK_TRANSFER, Số tiền: 600000.00 đ, Nợ còn lại: 0 đ',600000.00,NULL,NULL,NULL,0.00,NULL,'2026-11-28 16:30:41.128557','Thanh toán hóa đơn (TT20261128-D00059FA)',29,29),(78,'CREATE','Loại: SERVICE, Dịch vụ: 450000.0000 đ, Thuốc: 0 đ, Thực thu: 450000.00 đ',0.00,450000.00,NULL,0.00,NULL,NULL,'2026-11-28 16:30:41.267680','Lập hóa đơn mới từ lượt khám VIS10051',30,29),(79,'PAYMENT','Phương thức: CASH, Số tiền: 450000.00 đ, Nợ còn lại: 0 đ',450000.00,NULL,NULL,NULL,0.00,NULL,'2026-11-28 16:30:41.395533','Thanh toán hóa đơn (TT20261128-2D2778CB)',30,29),(80,'CREATE','Loại: SERVICE, Dịch vụ: 2400000.0000 đ, Thuốc: 0 đ, Thực thu: 2400000.00 đ',0.00,2400000.00,NULL,0.00,NULL,NULL,'2026-11-28 16:30:41.651875','Lập hóa đơn mới từ lượt khám VIS10052',31,29),(81,'PAYMENT','Phương thức: BANK_TRANSFER, Số tiền: 2400000.00 đ, Nợ còn lại: 0 đ',2400000.00,NULL,NULL,NULL,0.00,NULL,'2026-11-28 16:30:41.964534','Thanh toán hóa đơn (TT20261128-06F15B8C)',31,29),(82,'CREATE','Loại: SERVICE, Dịch vụ: 650000.0000 đ, Thuốc: 0 đ, Thực thu: 650000.00 đ',0.00,650000.00,NULL,0.00,NULL,NULL,'2026-11-28 16:30:42.241951','Lập hóa đơn mới từ lượt khám VIS10049',32,29),(83,'PAYMENT','Phương thức: CASH, Số tiền: 650000.00 đ, Nợ còn lại: 0 đ',650000.00,NULL,NULL,NULL,0.00,NULL,'2026-11-28 16:30:42.401382','Thanh toán hóa đơn (TT20261128-6C550ECA)',32,29);
/*!40000 ALTER TABLE `invoice_audit_logs` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `invoice_items`
--

DROP TABLE IF EXISTS `invoice_items`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `invoice_items` (
  `item_id` bigint NOT NULL AUTO_INCREMENT,
  `item_type` varchar(20) NOT NULL DEFAULT 'SERVICE',
  `invoice_id` bigint NOT NULL,
  `performed_id` bigint DEFAULT NULL,
  `prescription_item_id` bigint DEFAULT NULL,
  `service_id` bigint DEFAULT NULL,
  `medication_id` bigint DEFAULT NULL,
  `batch_id` bigint DEFAULT NULL,
  `item_name` varchar(200) NOT NULL,
  `quantity` decimal(5,2) NOT NULL DEFAULT '1.00',
  `unit` varchar(30) DEFAULT NULL,
  `usage_instruction` varchar(255) DEFAULT NULL,
  `unit_price` decimal(15,2) NOT NULL DEFAULT '0.00',
  `final_amount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `line_order` int NOT NULL DEFAULT '1' COMMENT 'Thß╗® tß╗▒ ph├ón bß╗ò chß╗æt l├║c tß║ío',
  `discount_amount` decimal(15,2) NOT NULL DEFAULT '0.00' COMMENT 'Giß║úm trß╗½ ph├ón bß╗ò',
  `payable_amount` decimal(15,2) NOT NULL DEFAULT '0.00' COMMENT 'Phß║úi trß║ú sau giß║úm trß╗½',
  `paid_amount` decimal(15,2) NOT NULL DEFAULT '0.00' COMMENT '─É├ú thanh to├ín',
  `remaining_debt` decimal(15,2) NOT NULL DEFAULT '0.00' COMMENT 'C├▓n nß╗ú',
  `payment_status` varchar(20) NOT NULL DEFAULT 'UNPAID' COMMENT 'UNPAID, PARTIAL, PAID',
  `vat_amount` decimal(15,2) NOT NULL,
  `vat_rate` decimal(5,2) NOT NULL,
  PRIMARY KEY (`item_id`),
  KEY `fk_ii_invoice` (`invoice_id`),
  KEY `fk_ii_ps` (`performed_id`),
  KEY `fk_ii_svc` (`service_id`),
  KEY `fk_item_prescription_item` (`prescription_item_id`),
  KEY `fk_item_medication` (`medication_id`),
  KEY `fk_item_batch` (`batch_id`),
  CONSTRAINT `fk_ii_invoice` FOREIGN KEY (`invoice_id`) REFERENCES `invoices` (`invoice_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_ii_ps` FOREIGN KEY (`performed_id`) REFERENCES `performed_services` (`performed_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_ii_svc` FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_item_batch` FOREIGN KEY (`batch_id`) REFERENCES `material_batches` (`batch_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_item_medication` FOREIGN KEY (`medication_id`) REFERENCES `medications` (`medication_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_item_prescription_item` FOREIGN KEY (`prescription_item_id`) REFERENCES `prescription_items` (`item_id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=76 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `invoice_items`
--

LOCK TABLES `invoice_items` WRITE;
/*!40000 ALTER TABLE `invoice_items` DISABLE KEYS */;
INSERT INTO `invoice_items` VALUES (4,'SERVICE',3,9,NULL,6,NULL,NULL,'Dịch vụ kiểm thử hóa đơn',1.00,NULL,NULL,500000.00,500000.00,1,0.00,500000.00,0.00,500000.00,'UNPAID',0.00,0.00),(5,'SERVICE',3,8,NULL,6,NULL,NULL,'Dịch vụ kiểm thử hóa đơn',1.00,NULL,NULL,500000.00,500000.00,1,0.00,500000.00,0.00,500000.00,'UNPAID',0.00,0.00),(6,'SERVICE',4,14,NULL,6,NULL,NULL,'Dịch vụ kiểm thử hóa đơn',1.00,NULL,NULL,10000.00,10000.00,1,0.00,10000.00,0.00,10000.00,'UNPAID',0.00,0.00),(7,'SERVICE',4,13,NULL,11,NULL,NULL,'Chụp Cephalometric sọ nghiêng',2.00,NULL,NULL,200000.00,400000.00,1,0.00,400000.00,0.00,400000.00,'UNPAID',0.00,0.00),(8,'SERVICE',5,15,NULL,7,NULL,NULL,'Chụp X-quang quanh chóp (Periapical)',1.00,NULL,NULL,50000.00,50000.00,1,0.00,50000.00,0.00,50000.00,'UNPAID',0.00,0.00),(9,'SERVICE',6,15,NULL,7,NULL,NULL,'Chụp X-quang quanh chóp (Periapical)',1.00,NULL,NULL,50000.00,50000.00,1,0.00,50000.00,0.00,50000.00,'UNPAID',0.00,0.00),(10,'SERVICE',7,17,NULL,11,NULL,NULL,'Chụp Cephalometric sọ nghiêng',1.00,NULL,NULL,200000.00,200000.00,1,0.00,200000.00,0.00,200000.00,'UNPAID',0.00,0.00),(11,'SERVICE',8,16,NULL,6,NULL,NULL,'Dịch vụ kiểm thử hóa đơn',1.00,NULL,NULL,500000.00,500000.00,1,0.00,500000.00,0.00,500000.00,'UNPAID',0.00,0.00),(12,'MEDICINE',9,NULL,1,NULL,5,1,'Thuốc mô phỏng V8 FD550812',4.00,'Viên','Chi la du lieu kiem thu, khong dung dieu tri',5000.00,20000.00,1,0.00,20000.00,20000.00,0.00,'PAID',0.00,0.00),(13,'MEDICINE',9,NULL,1,NULL,5,2,'Thuốc mô phỏng V8 FD550812',6.00,'Viên','Chi la du lieu kiem thu, khong dung dieu tri',5000.00,30000.00,1,0.00,30000.00,30000.00,0.00,'PAID',0.00,0.00),(14,'SERVICE',10,18,NULL,6,NULL,NULL,'Dịch vụ kiểm thử hóa đơn',1.00,NULL,NULL,500000.00,500000.00,1,0.00,500000.00,0.00,500000.00,'UNPAID',0.00,0.00),(15,'SERVICE',11,20,NULL,11,NULL,NULL,'Chụp Cephalometric sọ nghiêng',1.00,NULL,NULL,200000.00,200000.00,1,0.00,200000.00,200000.00,0.00,'PAID',0.00,0.00),(16,'SERVICE',11,19,NULL,6,NULL,NULL,'Dịch vụ kiểm thử hóa đơn',1.00,NULL,NULL,500000.00,500000.00,1,0.00,500000.00,500000.00,0.00,'PAID',0.00,0.00),(17,'MEDICINE',12,NULL,2,NULL,4,NULL,'giảm đau',20.00,'vien','thuoc thu',10000.00,200000.00,1,0.00,200000.00,200000.00,0.00,'PAID',0.00,0.00),(18,'MEDICINE',13,NULL,4,NULL,4,NULL,'giảm đau',5.00,'vien','test thu thuoc2',10000.00,50000.00,1,0.00,50000.00,50000.00,0.00,'PAID',0.00,0.00),(19,'SERVICE',14,23,NULL,5,NULL,NULL,'testtest1',16.00,NULL,NULL,10000.00,160000.00,1,0.00,160000.00,0.00,160000.00,'UNPAID',0.00,0.00),(20,'MEDICINE',14,NULL,7,NULL,NULL,NULL,'Augmentin 1g',10.00,'Viên','Ngày uống 2 lần, mỗi lần 1 viên sáng/chiều sau ăn no',22000.00,220000.00,2,0.00,220000.00,0.00,220000.00,'UNPAID',11000.00,5.00),(21,'MEDICINE',14,NULL,8,NULL,NULL,NULL,'Ibuprofen 400mg',8.00,'Viên','Ngày uống 2 lần, mỗi lần 1 viên sau ăn khi đau',3500.00,28000.00,3,0.00,28000.00,0.00,28000.00,'UNPAID',1400.00,5.00),(22,'MEDICINE',14,NULL,9,NULL,NULL,NULL,'Alphachymotrypsin 4.2mg',15.00,'Viên','Ngậm dưới lưỡi ngày 3 lần, mỗi lần 1 viên sau ăn',3500.00,52500.00,4,0.00,52500.00,0.00,52500.00,'UNPAID',2625.00,5.00),(23,'MEDICINE',14,NULL,10,NULL,NULL,NULL,'Nước súc miệng Kin Gingival 0.12%',1.00,'Chai','Súc miệng nhẹ nhàng từ ngày thứ 2, ngày 2 lần',130000.00,130000.00,5,0.00,130000.00,0.00,130000.00,'UNPAID',6500.00,5.00),(24,'SERVICE',15,23,NULL,5,NULL,NULL,'testtest1',16.00,NULL,NULL,10000.00,160000.00,1,0.00,160000.00,160000.00,0.00,'PAID',0.00,0.00),(25,'SERVICE',16,35,NULL,9,NULL,NULL,'Chụp CT ConeBeam 3D khảo sát xương',1.00,NULL,NULL,500000.00,500000.00,1,0.00,500000.00,500000.00,0.00,'PAID',0.00,0.00),(26,'SERVICE',16,34,NULL,9,NULL,NULL,'Chụp CT ConeBeam 3D khảo sát xương',1.00,NULL,NULL,500000.00,500000.00,2,0.00,500000.00,500000.00,0.00,'PAID',0.00,0.00),(27,'SERVICE',16,33,NULL,9,NULL,NULL,'Chụp CT ConeBeam 3D khảo sát xương',1.00,NULL,NULL,500000.00,500000.00,3,0.00,500000.00,500000.00,0.00,'PAID',0.00,0.00),(28,'SERVICE',17,29,NULL,9,NULL,NULL,'Chụp CT ConeBeam 3D khảo sát xương',1.00,NULL,NULL,500000.00,500000.00,1,0.00,500000.00,500000.00,0.00,'PAID',0.00,0.00),(29,'SERVICE',17,38,NULL,11,NULL,NULL,'Chụp Cephalometric sọ nghiêng',1.00,NULL,NULL,200000.00,200000.00,2,0.00,200000.00,200000.00,0.00,'PAID',0.00,0.00),(30,'SERVICE',17,40,NULL,7,NULL,NULL,'Chụp X-quang quanh chóp (Periapical)',1.00,NULL,NULL,50000.00,50000.00,3,0.00,50000.00,50000.00,0.00,'PAID',0.00,0.00),(31,'SERVICE',17,39,NULL,10,NULL,NULL,'Xét nghiệm máu đông (PT/APTT/INR)',1.00,NULL,NULL,200000.00,200000.00,4,0.00,200000.00,200000.00,0.00,'PAID',0.00,0.00),(32,'SERVICE',18,52,NULL,5,NULL,NULL,'Đắp Composite thẩm mỹ & Đánh bóng hoàn tất',1.00,NULL,NULL,5000.00,5000.00,1,0.00,5000.00,5000.00,0.00,'PAID',0.00,0.00),(33,'SERVICE',18,51,NULL,5,NULL,NULL,'Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding',1.00,NULL,NULL,5000.00,5000.00,2,0.00,5000.00,5000.00,0.00,'PAID',0.00,0.00),(34,'SERVICE',18,50,NULL,11,NULL,NULL,'Chụp Cephalometric sọ nghiêng',1.00,NULL,NULL,200000.00,200000.00,3,0.00,200000.00,200000.00,0.00,'PAID',0.00,0.00),(35,'SERVICE',19,57,NULL,10,NULL,NULL,'nhổ răng số 1',1.00,NULL,NULL,100000.00,100000.00,1,0.00,100000.00,100000.00,0.00,'PAID',0.00,0.00),(36,'SERVICE',19,56,NULL,10,NULL,NULL,'Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding',2.00,NULL,NULL,100000.00,200000.00,2,0.00,200000.00,200000.00,0.00,'PAID',0.00,0.00),(37,'SERVICE',19,53,NULL,7,NULL,NULL,'Chụp X-quang quanh chóp (Periapical)',1.00,NULL,NULL,50000.00,50000.00,3,0.00,50000.00,50000.00,0.00,'PAID',0.00,0.00),(38,'MEDICINE',19,NULL,15,NULL,NULL,NULL,'Rodogyl',20.00,'Viên','Ngày uống 2 lần, mỗi lần 2 viên trong bữa ăn',7000.00,140000.00,4,0.00,140000.00,140000.00,0.00,'PAID',7000.00,5.00),(39,'MEDICINE',19,NULL,16,NULL,NULL,NULL,'Nước súc miệng Kin Gingival 0.12%',1.00,'Chai','Súc miệng ngày 2 lần sau đánh răng sáng và tối',130000.00,130000.00,5,0.00,130000.00,130000.00,0.00,'PAID',6500.00,5.00),(40,'SERVICE',20,59,NULL,10,NULL,NULL,'nhổ răng số 3',2.00,NULL,NULL,110000.00,220000.00,1,523.81,219476.19,0.00,219476.19,'UNPAID',0.00,0.00),(41,'SERVICE',20,58,NULL,10,NULL,NULL,'nhổ răng số 2',2.00,NULL,NULL,100000.00,200000.00,2,476.19,199523.81,0.00,199523.81,'UNPAID',0.00,0.00),(42,'SERVICE',21,59,NULL,10,NULL,NULL,'nhổ răng số 3',2.00,NULL,NULL,110000.00,220000.00,1,0.00,220000.00,0.00,220000.00,'UNPAID',0.00,0.00),(43,'SERVICE',21,58,NULL,10,NULL,NULL,'nhổ răng số 2',2.00,NULL,NULL,100000.00,200000.00,2,0.00,200000.00,0.00,200000.00,'UNPAID',0.00,0.00),(44,'SERVICE',22,69,NULL,10,NULL,NULL,'nhổ răng số 3',2.00,NULL,NULL,110000.00,220000.00,1,1571.43,218428.57,218428.57,0.00,'PAID',0.00,0.00),(45,'SERVICE',22,68,NULL,10,NULL,NULL,'nhổ răng số 2',2.00,NULL,NULL,100000.00,200000.00,2,1428.57,198571.43,198571.43,0.00,'PAID',0.00,0.00),(46,'SERVICE',23,70,NULL,19,NULL,NULL,'Tiểu phẫu nhổ răng khôn mọc lệch R48',1.00,'Răng',NULL,2500000.00,2500000.00,1,0.00,2500000.00,1500000.00,1000000.00,'PARTIAL',0.00,0.00),(47,'SERVICE',24,64,NULL,7,NULL,NULL,'Xử lý bề mặt men ngà (Etching & Bonding)',2.00,NULL,NULL,125000.00,250000.00,1,0.00,250000.00,100000.00,150000.00,'PARTIAL',0.00,0.00),(48,'SERVICE',25,74,NULL,29,NULL,NULL,'Gắn răng tạm bảo vệ tủy',1.00,NULL,NULL,5000000.00,5000000.00,1,0.00,5000000.00,0.00,5000000.00,'UNPAID',0.00,0.00),(49,'SERVICE',25,73,NULL,29,NULL,NULL,'Mài sửa soạn cùi răng & Lấy dấu chính xác',1.00,NULL,NULL,5000000.00,5000000.00,2,0.00,5000000.00,0.00,5000000.00,'UNPAID',0.00,0.00),(50,'SERVICE',25,72,NULL,7,NULL,NULL,'Chụp X-quang quanh chóp (Periapical)',1.00,NULL,NULL,50000.00,50000.00,3,0.00,50000.00,0.00,50000.00,'UNPAID',0.00,0.00),(51,'SERVICE',26,63,NULL,7,NULL,NULL,'Đắp Composite thẩm mỹ & Đánh bóng hoàn tất',2.00,NULL,NULL,40000.00,80000.00,1,4000.00,76000.00,0.00,76000.00,'UNPAID',0.00,0.00),(52,'SERVICE',26,62,NULL,7,NULL,NULL,'Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding',2.00,NULL,NULL,30000.00,60000.00,2,3000.00,57000.00,0.00,57000.00,'UNPAID',0.00,0.00),(53,'SERVICE',26,61,NULL,7,NULL,NULL,'Chụp X-quang quanh chóp (Periapical)',1.00,NULL,NULL,50000.00,50000.00,3,2500.00,47500.00,0.00,47500.00,'UNPAID',0.00,0.00),(54,'SERVICE',26,60,NULL,10,NULL,NULL,'Xét nghiệm máu đông (PT/APTT/INR)',1.00,NULL,NULL,200000.00,200000.00,4,10000.00,190000.00,0.00,190000.00,'UNPAID',0.00,0.00),(55,'SERVICE',26,48,NULL,5,NULL,NULL,'testtest1',1.00,NULL,NULL,10000.00,10000.00,5,500.00,9500.00,0.00,9500.00,'UNPAID',0.00,0.00),(56,'SERVICE',26,47,NULL,5,NULL,NULL,'testtest1',1.00,NULL,NULL,10000.00,10000.00,6,500.00,9500.00,0.00,9500.00,'UNPAID',0.00,0.00),(57,'SERVICE',26,46,NULL,9,NULL,NULL,'Chụp CT ConeBeam 3D khảo sát xương',5.00,NULL,NULL,500000.00,2500000.00,7,125000.00,2375000.00,0.00,2375000.00,'UNPAID',0.00,0.00),(58,'SERVICE',26,44,NULL,12,NULL,NULL,'cạo vôi răng1',17.00,NULL,NULL,150000.00,2550000.00,8,127500.00,2422500.00,0.00,2422500.00,'UNPAID',0.00,0.00),(59,'SERVICE',27,107,NULL,56,NULL,NULL,'nhổ răng',1.00,NULL,NULL,100000.00,100000.00,1,0.00,100000.00,100000.00,0.00,'PAID',0.00,0.00),(60,'SERVICE',27,106,NULL,7,NULL,NULL,'Chụp X-quang quanh chóp (Periapical)',1.00,NULL,NULL,50000.00,50000.00,2,0.00,50000.00,50000.00,0.00,'PAID',0.00,0.00),(61,'SERVICE',27,105,NULL,56,NULL,NULL,'x-quang',1.00,NULL,NULL,100000.00,100000.00,3,0.00,100000.00,100000.00,0.00,'PAID',0.00,0.00),(62,'SERVICE',27,104,NULL,56,NULL,NULL,'Khám lâm sàng và giải thích',1.00,NULL,NULL,100000.00,100000.00,4,0.00,100000.00,100000.00,0.00,'PAID',0.00,0.00),(63,'SERVICE',28,110,NULL,17,NULL,NULL,'TrÃ¡m rÄng tháº©m má»¹ Composite 3M',1.00,NULL,NULL,450000.00,450000.00,1,0.00,450000.00,450000.00,0.00,'PAID',0.00,0.00),(64,'SERVICE',28,109,NULL,15,NULL,NULL,'Láº¥y cao rÄng & ÄÃ¡nh bÃ³ng siÃªu Ã¢m',1.00,NULL,NULL,300000.00,300000.00,2,0.00,300000.00,300000.00,0.00,'PAID',0.00,0.00),(65,'SERVICE',28,108,NULL,14,NULL,NULL,'KhÃ¡m & TÆ° váº¥n tá»ng quÃ¡t',1.00,NULL,NULL,150000.00,150000.00,3,0.00,150000.00,150000.00,0.00,'PAID',0.00,0.00),(66,'SERVICE',29,115,NULL,17,NULL,NULL,'TrÃ¡m rÄng tháº©m má»¹ Composite 3M',1.00,NULL,NULL,450000.00,450000.00,1,0.00,450000.00,450000.00,0.00,'PAID',0.00,0.00),(67,'SERVICE',29,114,NULL,14,NULL,NULL,'KhÃ¡m & TÆ° váº¥n tá»ng quÃ¡t',1.00,NULL,NULL,150000.00,150000.00,2,0.00,150000.00,150000.00,0.00,'PAID',0.00,0.00),(68,'SERVICE',30,117,NULL,15,NULL,NULL,'Láº¥y cao rÄng & ÄÃ¡nh bÃ³ng siÃªu Ã¢m',1.00,NULL,NULL,300000.00,300000.00,1,0.00,300000.00,300000.00,0.00,'PAID',0.00,0.00),(69,'SERVICE',30,116,NULL,14,NULL,NULL,'KhÃ¡m & TÆ° váº¥n tá»ng quÃ¡t',1.00,NULL,NULL,150000.00,150000.00,2,0.00,150000.00,150000.00,0.00,'PAID',0.00,0.00),(70,'SERVICE',31,120,NULL,17,NULL,NULL,'TrÃ¡m rÄng tháº©m má»¹ Composite 3M',1.00,NULL,NULL,450000.00,450000.00,1,0.00,450000.00,450000.00,0.00,'PAID',0.00,0.00),(71,'SERVICE',31,119,NULL,18,NULL,NULL,'Äiá»u trá» tá»§y rÄng hÃ m (Ná»i nha)',1.00,NULL,NULL,1800000.00,1800000.00,2,0.00,1800000.00,1800000.00,0.00,'PAID',0.00,0.00),(72,'SERVICE',31,118,NULL,14,NULL,NULL,'KhÃ¡m & TÆ° váº¥n tá»ng quÃ¡t',1.00,NULL,NULL,150000.00,150000.00,3,0.00,150000.00,150000.00,0.00,'PAID',0.00,0.00),(73,'SERVICE',32,113,NULL,36,NULL,NULL,'HÃ n rÄng sÃ¢u',1.00,NULL,NULL,100000.00,100000.00,1,0.00,100000.00,100000.00,0.00,'PAID',0.00,0.00),(74,'SERVICE',32,112,NULL,33,NULL,NULL,'Äiá»u trá» tá»§y rÄng 01 chÃ¢n',1.00,NULL,NULL,400000.00,400000.00,2,0.00,400000.00,400000.00,0.00,'PAID',0.00,0.00),(75,'SERVICE',32,111,NULL,14,NULL,NULL,'KhÃ¡m & TÆ° váº¥n tá»ng quÃ¡t',1.00,NULL,NULL,150000.00,150000.00,3,0.00,150000.00,150000.00,0.00,'PAID',0.00,0.00);
/*!40000 ALTER TABLE `invoice_items` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `invoices`
--

DROP TABLE IF EXISTS `invoices`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `invoices` (
  `invoice_id` bigint NOT NULL AUTO_INCREMENT,
  `invoice_code` varchar(20) NOT NULL,
  `invoice_type` varchar(20) NOT NULL DEFAULT 'SERVICE',
  `visit_id` bigint NOT NULL,
  `prescription_id` bigint DEFAULT NULL,
  `profile_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `cashier_id` bigint NOT NULL,
  `promotion_id` bigint DEFAULT NULL,
  `voucher_id` bigint DEFAULT NULL,
  `total_service_amount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `discount_amount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `promotion_discount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `point_discount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `total_amount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `paid_amount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `remaining_debt` decimal(15,2) NOT NULL DEFAULT '0.00',
  `payment_status` enum('CANCELLED','PAID','PARTIAL','UNPAID') NOT NULL,
  `issued_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `notes` text,
  `adjusted_by` bigint DEFAULT NULL COMMENT 'Nhân sự điều chỉnh hóa đơn (SCR-21.4)',
  `adjustment_reason` varchar(500) DEFAULT NULL COMMENT 'Lý do điều chỉnh hóa đơn (SCR-21.4)',
  `signature_hash` text COMMENT 'Chữ ký điện tử trên hóa đơn nếu áp dụng (FT21)',
  `status` enum('CANCELLED','CONFIRMED','DRAFT') NOT NULL,
  `surcharge_amount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `surcharge_description` varchar(500) DEFAULT NULL,
  `total_medicine_amount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `surcharge_paid_amount` decimal(15,2) NOT NULL DEFAULT '0.00' COMMENT '─É├ú trß║ú phß║ºn phß╗Ñ thu',
  `surcharge_remaining_debt` decimal(15,2) NOT NULL DEFAULT '0.00' COMMENT 'C├▓n nß╗ú phß║ºn phß╗Ñ thu',
  `points_redeemed` int DEFAULT '0',
  `total_vat_amount` decimal(15,2) NOT NULL,
  `signature_url` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`invoice_id`),
  UNIQUE KEY `uk_invoice_code` (`invoice_code`),
  KEY `idx_inv_profile` (`profile_id`),
  KEY `idx_inv_branch_date` (`branch_id`,`issued_at`),
  KEY `fk_inv_visit` (`visit_id`),
  KEY `fk_inv_cashier` (`cashier_id`),
  KEY `fk_inv_promo` (`promotion_id`),
  KEY `fk_inv_voucher` (`voucher_id`),
  KEY `fk_inv_adjust` (`adjusted_by`),
  KEY `idx_inv_status` (`status`),
  KEY `idx_inv_payment_status` (`payment_status`),
  KEY `fk_inv_prescription` (`prescription_id`),
  KEY `idx_inv_type` (`invoice_type`),
  CONSTRAINT `fk_inv_adjust` FOREIGN KEY (`adjusted_by`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_inv_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_inv_cashier` FOREIGN KEY (`cashier_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_inv_prescription` FOREIGN KEY (`prescription_id`) REFERENCES `prescriptions` (`prescription_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_inv_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_inv_promo` FOREIGN KEY (`promotion_id`) REFERENCES `promotions` (`promotion_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_inv_visit` FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_inv_voucher` FOREIGN KEY (`voucher_id`) REFERENCES `patient_vouchers` (`voucher_id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=33 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Hóa đơn điều trị';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `invoices`
--

LOCK TABLES `invoices` WRITE;
/*!40000 ALTER TABLE `invoices` DISABLE KEYS */;
INSERT INTO `invoices` VALUES (3,'HD20261024-FB851DD0','SERVICE',7,NULL,1,1,2,NULL,NULL,1000000.00,0.00,0.00,0.00,1000000.00,1000000.00,0.00,'PAID','2026-10-24 14:01:21','2026-10-24 14:05:03','',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(4,'HD20261026-1AEB366C','SERVICE',9,NULL,2,1,2,NULL,NULL,410000.00,0.00,0.00,0.00,460000.00,460000.00,0.00,'PAID','2026-10-26 08:48:46','2026-10-26 11:19:19','1',2,'0',NULL,'CONFIRMED',50000.00,'niềng',0.00,0.00,0.00,0,0.00,NULL),(5,'HD20261026-137270EA','SERVICE',9,NULL,2,1,2,NULL,NULL,50000.00,0.00,0.00,0.00,50000.00,0.00,50000.00,'CANCELLED','2026-10-26 10:21:20','2026-10-26 10:26:26','',2,'nham',NULL,'CANCELLED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(6,'HD20261026-55E49235','SERVICE',9,NULL,2,1,2,NULL,NULL,50000.00,0.00,0.00,111000.00,139000.00,139000.00,0.00,'PAID','2026-10-26 11:20:02','2026-10-26 11:35:44','',2,'2',NULL,'CONFIRMED',200000.00,'1',0.00,0.00,0.00,0,0.00,NULL),(7,'HD20261026-170530A6','SERVICE',9,NULL,2,1,3,NULL,NULL,200000.00,0.00,0.00,0.00,200000.00,100000.00,100000.00,'PARTIAL','2026-10-26 12:50:03','2026-10-28 15:12:55','',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(8,'HD20261026-D523B640','SERVICE',7,NULL,1,1,3,1,NULL,500000.00,0.00,50000.00,300000.00,150000.00,0.00,150000.00,'UNPAID','2026-10-26 12:50:55','2026-10-26 12:50:55','',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(9,'HDT20261028-C5FF93E9','MEDICINE',13,1,2,1,2,NULL,NULL,50000.00,0.00,0.00,0.00,50000.00,50000.00,0.00,'PAID','2026-10-28 23:00:54','2026-11-19 09:54:17','',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(10,'HD20261028-949760C0','SERVICE',13,NULL,2,1,2,NULL,NULL,500000.00,0.00,0.00,0.00,500000.00,0.00,500000.00,'UNPAID','2026-10-28 23:01:15','2026-10-28 23:01:15','',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(11,'HD20261029-3C996261','SERVICE',9,NULL,2,1,3,NULL,NULL,700000.00,0.00,0.00,10000.00,700000.00,700000.00,0.00,'PAID','2026-10-29 00:44:24','2026-11-01 22:53:44','',3,'mac cai',NULL,'CONFIRMED',10000.00,'mac cai',0.00,0.00,10000.00,0,0.00,NULL),(12,'HD20261029-DE2F0C37','MEDICINE',9,2,2,1,3,NULL,NULL,0.00,0.00,0.00,0.00,200000.00,200000.00,0.00,'PAID','2026-10-29 00:48:28','2026-11-05 21:54:55','',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,200000.00,0.00,0.00,0,0.00,NULL),(13,'HD20261029-0E26A848','MEDICINE',9,4,2,1,3,NULL,NULL,0.00,0.00,0.00,0.00,50000.00,50000.00,0.00,'PAID','2026-10-29 10:43:02','2026-11-05 21:54:05','',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,50000.00,0.00,0.00,0,0.00,NULL),(14,'HD20261105-D650C882','MIXED',15,6,15,1,3,NULL,NULL,160000.00,0.00,0.00,0.00,590500.00,0.00,590500.00,'CANCELLED','2026-11-05 13:16:42','2026-11-05 13:17:25','',3,'nham',NULL,'CANCELLED',0.00,NULL,430500.00,0.00,0.00,0,21525.00,NULL),(15,'HD20261105-8A651D6A','SERVICE',15,NULL,15,1,3,NULL,NULL,160000.00,0.00,0.00,0.00,160000.00,160000.00,0.00,'PAID','2026-11-05 13:18:30','2026-11-05 20:52:31','',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(16,'HD20261106-487F9225','SERVICE',17,NULL,2,1,3,NULL,NULL,1500000.00,0.00,0.00,0.00,1500000.00,1500000.00,0.00,'PAID','2026-11-06 20:09:08','2026-11-08 16:33:02','',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(17,'HD20261108-593D482B','SERVICE',16,NULL,15,1,3,NULL,NULL,950000.00,0.00,0.00,0.00,950000.00,950000.00,0.00,'PAID','2026-11-08 16:28:45','2026-11-08 16:29:22','',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(18,'HD20261108-430EDB33','SERVICE',19,NULL,1,1,2,NULL,NULL,210000.00,0.00,0.00,0.00,210000.00,210000.00,0.00,'PAID','2026-11-08 22:21:50','2026-11-08 22:25:44','',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(19,'HD20261108-052EC022','MIXED',21,9,14,1,2,NULL,NULL,350000.00,0.00,0.00,0.00,620000.00,620000.00,0.00,'PAID','2026-11-08 22:39:19','2026-11-08 22:39:52','',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,270000.00,0.00,0.00,0,13500.00,NULL),(20,'HD20261109-34353A02','SERVICE',22,NULL,14,1,3,NULL,NULL,420000.00,0.00,0.00,1000.00,419000.00,0.00,419000.00,'CANCELLED','2026-11-09 16:27:16','2026-11-09 16:38:06','',3,'nham',NULL,'CANCELLED',0.00,NULL,0.00,0.00,0.00,100,0.00,NULL),(21,'HD20261109-0DAB97DE','SERVICE',22,NULL,14,1,3,NULL,NULL,420000.00,0.00,0.00,0.00,420000.00,0.00,420000.00,'CANCELLED','2026-11-09 17:28:27','2026-11-09 22:44:31','',2,'nham',NULL,'CANCELLED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(22,'HD20261109-60A18B14','SERVICE',22,NULL,14,1,2,NULL,NULL,420000.00,0.00,0.00,3000.00,417000.00,417000.00,0.00,'PAID','2026-11-09 22:54:56','2026-11-09 22:55:43','',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,300,0.00,NULL),(23,'HD-SEED-001','SERVICE',23,NULL,16,1,12,NULL,NULL,2500000.00,0.00,0.00,0.00,2500000.00,1500000.00,1000000.00,'PARTIAL','2026-11-12 19:34:05','2026-11-12 19:34:05','Hóa đơn tiểu phẫu R48 (đã thanh toán 1.5tr, còn nợ 1tr)',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(24,'HD20261112-18EB4AFE','SERVICE',18,NULL,15,1,3,NULL,NULL,250000.00,0.00,0.00,0.00,250000.00,100000.00,150000.00,'PARTIAL','2026-11-12 19:42:02','2026-11-13 21:14:23','',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(25,'HD20261114-086DD624','SERVICE',34,NULL,19,1,3,NULL,NULL,10050000.00,0.00,0.00,0.00,10050000.00,0.00,10050000.00,'CANCELLED','2026-11-14 16:26:15','2026-11-14 16:35:14','',3,'nham',NULL,'CANCELLED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(26,'HD20261119-2A4BA6D7','SERVICE',18,NULL,15,1,3,NULL,NULL,5460000.00,273000.00,0.00,0.00,5187000.00,0.00,5187000.00,'UNPAID','2026-11-19 13:02:25','2026-11-19 13:02:25','',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(27,'HD20261125-5BC07128','SERVICE',58,NULL,4,1,3,NULL,NULL,350000.00,0.00,0.00,0.00,350000.00,350000.00,0.00,'PAID','2026-11-25 23:03:13','2026-11-25 23:03:47','',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,0,0.00,'/uploads/signatures/invoice_1795622592557_0732cbea.png'),(28,'HD20261128-A1A4E519','SERVICE',62,NULL,33,499,29,NULL,NULL,900000.00,0.00,0.00,0.00,900000.00,900000.00,0.00,'PAID','2026-11-28 16:30:41','2026-11-28 16:30:41','Thanh toán viện phí điều trị tại Cơ sở Hòa Lạc',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(29,'HD20261128-BE469725','SERVICE',64,NULL,34,499,29,NULL,NULL,600000.00,0.00,0.00,0.00,600000.00,600000.00,0.00,'PAID','2026-11-28 16:30:41','2026-11-28 16:30:41','Thanh toán viện phí điều trị tại Cơ sở Hòa Lạc',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(30,'HD20261128-744D7694','SERVICE',65,NULL,35,499,29,NULL,NULL,450000.00,0.00,0.00,0.00,450000.00,450000.00,0.00,'PAID','2026-11-28 16:30:41','2026-11-28 16:30:41','Thanh toán viện phí điều trị tại Cơ sở Hòa Lạc',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(31,'HD20261128-C030BAFA','SERVICE',66,NULL,36,499,29,NULL,NULL,2400000.00,0.00,0.00,0.00,2400000.00,2400000.00,0.00,'PAID','2026-11-28 16:30:42','2026-11-28 16:30:42','Thanh toán viện phí điều trị tại Cơ sở Hòa Lạc',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL),(32,'HD20261128-AC1254EF','SERVICE',63,NULL,37,499,29,NULL,NULL,650000.00,0.00,0.00,0.00,650000.00,650000.00,0.00,'PAID','2026-11-28 16:30:42','2026-11-28 16:30:42','Thanh toán viện phí điều trị tại Cơ sở Hòa Lạc',NULL,NULL,NULL,'CONFIRMED',0.00,NULL,0.00,0.00,0.00,0,0.00,NULL);
/*!40000 ALTER TABLE `invoices` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `lab_external_orders`
--

DROP TABLE IF EXISTS `lab_external_orders`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `lab_external_orders` (
  `lab_order_id` bigint NOT NULL AUTO_INCREMENT,
  `order_item_id` bigint NOT NULL,
  `lab_partner_name` varchar(150) NOT NULL,
  `sample_code` varchar(50) NOT NULL,
  `sample_type` varchar(100) NOT NULL,
  `sent_at` datetime NOT NULL,
  `expected_result_date` datetime DEFAULT NULL,
  `received_result_at` datetime DEFAULT NULL,
  `lab_status` enum('PROCESSING','REJECTED','RESULT_RECEIVED','SENT') NOT NULL,
  `result_file_url` varchar(500) DEFAULT NULL,
  `notes` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`lab_order_id`),
  UNIQUE KEY `uk_lab_ext_item` (`order_item_id`),
  CONSTRAINT `fk_lab_ext_item` FOREIGN KEY (`order_item_id`) REFERENCES `paraclinical_order_items` (`order_item_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Mẫu xét nghiệm gửi Labo ngoài';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `lab_external_orders`
--

LOCK TABLES `lab_external_orders` WRITE;
/*!40000 ALTER TABLE `lab_external_orders` DISABLE KEYS */;
INSERT INTO `lab_external_orders` VALUES (1,14,'Phòng Lab Chẩn Đoán Hình Ảnh Việt Mỹ','LAB-EXT-SEED-01','Phim CBCT 3D','2026-11-12 19:34:06','2026-11-13 00:00:00',NULL,'SENT',NULL,'Gửi dựng phim 3D đánh giá ống thần kinh hàm dưới');
/*!40000 ALTER TABLE `lab_external_orders` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `labo_orders`
--

DROP TABLE IF EXISTS `labo_orders`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `labo_orders` (
  `labo_id` bigint NOT NULL AUTO_INCREMENT,
  `labo_code` varchar(20) NOT NULL,
  `visit_id` bigint NOT NULL,
  `profile_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `doctor_id` bigint NOT NULL,
  `supplier_id` bigint NOT NULL COMMENT 'Xưởng gia công Labo',
  `order_type` enum('NEW','REDO','WARRANTY') NOT NULL,
  `tooth_positions` varchar(100) NOT NULL,
  `material_type` varchar(100) NOT NULL COMMENT 'Cercon HT, Zirconia, Emax...',
  `shade_color` varchar(50) NOT NULL COMMENT 'Bảng so màu Vita: A1, A2, B1...',
  `cost_to_clinic` decimal(15,2) NOT NULL DEFAULT '0.00',
  `sent_date` date NOT NULL,
  `try_in_date` date DEFAULT NULL COMMENT 'Ngày hẹn thử sườn / thử răng sứ',
  `expected_date` date NOT NULL,
  `received_date` date DEFAULT NULL,
  `status` enum('DELIVERED','FITTED_SUCCESS','PROCESSING','RETURNED','SENT') NOT NULL,
  `notes` text,
  `bridge_info` varchar(100) DEFAULT NULL,
  `crown_info` varchar(100) DEFAULT NULL,
  `image_url` varchar(1000) DEFAULT NULL,
  `quantity` int DEFAULT NULL,
  `try_in_time` varchar(20) DEFAULT NULL,
  `unit_price` decimal(15,2) DEFAULT NULL,
  PRIMARY KEY (`labo_id`),
  UNIQUE KEY `uk_labo_code` (`labo_code`),
  KEY `fk_labo_visit` (`visit_id`),
  KEY `fk_labo_profile` (`profile_id`),
  KEY `fk_labo_branch` (`branch_id`),
  KEY `fk_labo_doctor` (`doctor_id`),
  KEY `fk_labo_supplier` (`supplier_id`),
  CONSTRAINT `fk_labo_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_labo_doctor` FOREIGN KEY (`doctor_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_labo_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_labo_supplier` FOREIGN KEY (`supplier_id`) REFERENCES `suppliers` (`supplier_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_labo_visit` FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=14 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Đơn đặt xưởng răng giả Labo';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `labo_orders`
--

LOCK TABLES `labo_orders` WRITE;
/*!40000 ALTER TABLE `labo_orders` DISABLE KEYS */;
INSERT INTO `labo_orders` VALUES (1,'LAB-0021',9,2,1,1,1,'NEW','R26','Răng sứ Zirconia DDBio cao cấp','A2 (3M)',1500000.00,'2026-10-25','2026-10-29','2026-10-30',NULL,'PROCESSING','Lấy dấu cao su 2 thì, đường hoàn tất bờ vai 0.5mm, khớp cắn chuẩn giải phẫu, bề mặt đánh bóng kỹ.',NULL,'Mão đơn lẻ R26','https://images.unsplash.com/photo-1588776814546-1ffcf47267a5?auto=format&fit=crop&w=800&q=80',1,'09:30',1500000.00),(2,'XN-2026-88',9,2,1,1,319,'NEW','Mẫu máu ngoại vi','Xét nghiệm đông máu PT/APTT/INR & Công thức máu (CBC)','Ống nghiệm EDTA/Citrate',350000.00,'2026-10-27','2026-10-28','2026-10-28','2026-10-28','DELIVERED','Bệnh nhân chuẩn bị cấy ghép Implant & nhổ răng khôn R38. Kiểm tra chỉ số đông máu: PT = 12.5s (bình thường), INR = 1.02. Đủ điều kiện phẫu thuật.',NULL,NULL,'https://images.unsplash.com/photo-1579154204601-01588f351e67?auto=format&fit=crop&w=800&q=80',1,'14:00',350000.00),(6,'LAB-V13-01',13,2,1,1,1,'NEW','R26','Răng sứ Zirconia DDBio cao cấp','A2 (3M)',1500000.00,'2026-10-27','2026-10-31','2026-11-01',NULL,'PROCESSING','Lấy dấu cao su 2 thì, đường hoàn tất bờ vai 0.5mm, khớp cắn chuẩn giải phẫu, bề mặt đánh bóng kỹ.',NULL,'Mão đơn lẻ R26','https://images.unsplash.com/photo-1588776814546-1ffcf47267a5?auto=format&fit=crop&w=800&q=80',1,'09:30',1500000.00),(7,'XN-V13-02',13,2,1,1,319,'NEW','Mẫu máu ngoại vi','Xét nghiệm đông máu PT/APTT/INR & Công thức máu (CBC)','Ống nghiệm EDTA/Citrate',350000.00,'2026-10-29','2026-10-30','2026-10-30','2026-10-30','DELIVERED','Bệnh nhân chuẩn bị cấy ghép Implant & nhổ răng khôn R38. Kiểm tra chỉ số đông máu: PT = 12.5s (bình thường), INR = 1.02. Đủ điều kiện phẫu thuật.',NULL,NULL,'https://images.unsplash.com/photo-1579154204601-01588f351e67?auto=format&fit=crop&w=800&q=80',1,'14:00',350000.00),(8,'LAB-V1-01',1,1,1,1,1,'NEW','R26','Răng sứ Zirconia DDBio cao cấp','A2 (3M)',1500000.00,'2026-10-28','2026-11-01','2026-11-02',NULL,'PROCESSING','Lấy dấu cao su 2 thì, đường hoàn tất bờ vai 0.5mm, khớp cắn chuẩn giải phẫu, bề mặt đánh bóng kỹ.',NULL,'Mão đơn lẻ R26','https://images.unsplash.com/photo-1588776814546-1ffcf47267a5?auto=format&fit=crop&w=800&q=80',1,'09:30',1500000.00),(9,'XN-V1-02',1,1,1,1,319,'NEW','Mẫu máu ngoại vi','Xét nghiệm đông máu PT/APTT/INR & Công thức máu (CBC)','Ống nghiệm EDTA/Citrate',350000.00,'2026-10-30','2026-10-31','2026-10-31','2026-10-31','DELIVERED','Bệnh nhân chuẩn bị cấy ghép Implant & nhổ răng khôn R38. Kiểm tra chỉ số đông máu: PT = 12.5s (bình thường), INR = 1.02. Đủ điều kiện phẫu thuật.',NULL,NULL,'https://images.unsplash.com/photo-1579154204601-01588f351e67?auto=format&fit=crop&w=800&q=80',1,'14:00',350000.00),(10,'LAB-SEED-01',24,17,2,10,603,'NEW','36','Zirconia DDBIO Đức','A2',1200000.00,'2026-11-12',NULL,'2026-11-16',NULL,'SENT','Gửi xưởng chế tác mão sứ R36',NULL,NULL,NULL,1,NULL,1200000.00),(11,'LAB-2026-016',50,21,1,17,604,'NEW','16','Mão toàn sứ Zirconia','Vita A2',1500000.00,'2026-11-20',NULL,'2026-11-22','2026-11-22','DELIVERED','Mẫu thử mão toàn sứ Zirconia R16 đã về phòng khám, sẵn sàng Thử mão.',NULL,NULL,NULL,1,NULL,1500000.00),(12,'LAB-2026-036',51,22,1,18,604,'NEW','36','Mão toàn sứ Zirconia','Vita A2',1500000.00,'2026-11-20',NULL,'2026-11-27',NULL,'SENT','Đang đặt chế tác tại Xưởng Labo Hải Đăng cho ca Combo Tủy & Sứ R36.',NULL,NULL,NULL,1,NULL,1500000.00);
/*!40000 ALTER TABLE `labo_orders` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `leave_requests`
--

DROP TABLE IF EXISTS `leave_requests`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `leave_requests` (
  `leave_id` bigint NOT NULL AUTO_INCREMENT,
  `staff_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `shift_id` bigint DEFAULT NULL COMMENT 'NULL = Nghỉ cả ngày, có giá trị = Khóa lịch theo ca cụ thể (FT42)',
  `leave_type` enum('ANNUAL','PERSONAL','SICK','UNPAID') NOT NULL,
  `is_emergency` tinyint(1) NOT NULL DEFAULT '0' COMMENT '1 = Nghỉ đột xuất có xác nhận riêng (FT42)',
  `start_date` date NOT NULL,
  `end_date` date NOT NULL,
  `reason` varchar(500) NOT NULL,
  `status` enum('APPROVED','CANCELLED','PENDING','REJECTED') NOT NULL,
  `submitted_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `reviewed_by` bigint DEFAULT NULL,
  `reviewed_at` datetime DEFAULT NULL,
  `review_note` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`leave_id`),
  KEY `fk_lr_staff` (`staff_id`),
  KEY `fk_lr_branch` (`branch_id`),
  KEY `fk_lr_shift` (`shift_id`),
  KEY `fk_lr_reviewer` (`reviewed_by`),
  CONSTRAINT `fk_lr_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_lr_reviewer` FOREIGN KEY (`reviewed_by`) REFERENCES `users` (`user_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_lr_shift` FOREIGN KEY (`shift_id`) REFERENCES `work_shifts` (`shift_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_lr_staff` FOREIGN KEY (`staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Yêu cầu nghỉ phép / Khóa lịch bác sĩ';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `leave_requests`
--

LOCK TABLES `leave_requests` WRITE;
/*!40000 ALTER TABLE `leave_requests` DISABLE KEYS */;
INSERT INTO `leave_requests` VALUES (1,9,1,5,'ANNUAL',0,'2026-11-15','2026-11-15','Tham dự hội thảo chuyên môn Răng Hàm Mặt','PENDING','2026-11-12 19:34:05',NULL,NULL,NULL);
/*!40000 ALTER TABLE `leave_requests` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `material_batches`
--

DROP TABLE IF EXISTS `material_batches`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `material_batches` (
  `batch_id` bigint NOT NULL AUTO_INCREMENT,
  `branch_id` bigint NOT NULL,
  `material_id` bigint NOT NULL,
  `batch_number` varchar(50) NOT NULL,
  `expiry_date` date NOT NULL,
  `quantity_remaining` decimal(12,3) NOT NULL,
  `import_price` decimal(15,2) NOT NULL DEFAULT '0.00',
  `supplier_id` bigint DEFAULT NULL,
  `status` enum('ACTIVE','EXPIRED','LOCKED','OUT_OF_STOCK','RECALLED') NOT NULL,
  PRIMARY KEY (`batch_id`),
  UNIQUE KEY `uk_mb` (`branch_id`,`material_id`,`batch_number`),
  KEY `idx_mb_expiry` (`branch_id`,`expiry_date`),
  KEY `fk_mb_mat` (`material_id`),
  KEY `fk_mb_supplier` (`supplier_id`),
  CONSTRAINT `fk_mb_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_mb_mat` FOREIGN KEY (`material_id`) REFERENCES `materials` (`material_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_mb_supplier` FOREIGN KEY (`supplier_id`) REFERENCES `suppliers` (`supplier_id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=10 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Lô vật tư có hạn dùng';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `material_batches`
--

LOCK TABLES `material_batches` WRITE;
/*!40000 ALTER TABLE `material_batches` DISABLE KEYS */;
INSERT INTO `material_batches` VALUES (1,1,1023,'LOT8-A-FD550812','2026-12-27',0.000,1000.00,NULL,'OUT_OF_STOCK'),(2,1,1023,'LOT8-B-FD550812','2027-04-26',10.000,1000.00,NULL,'ACTIVE'),(3,2,1,'LO-COMP-2026-01','2027-11-12',25.000,450000.00,1,'ACTIVE'),(4,2,3,'LO-TE-2026-01','2027-05-11',12.000,650000.00,2,'ACTIVE'),(5,2,6,'LO-GANG-2026-01','2028-05-05',50.000,110000.00,1,'ACTIVE'),(6,1,1,'LO-COMP-CN1-01','2027-11-12',18.000,450000.00,1,'ACTIVE');
/*!40000 ALTER TABLE `material_batches` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `material_consumptions`
--

DROP TABLE IF EXISTS `material_consumptions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `material_consumptions` (
  `consumption_id` bigint NOT NULL AUTO_INCREMENT,
  `visit_id` bigint NOT NULL,
  `performed_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `material_id` bigint NOT NULL,
  `batch_id` bigint NOT NULL,
  `quantity` decimal(12,3) NOT NULL,
  `consumed_by` bigint NOT NULL,
  `consumed_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`consumption_id`),
  UNIQUE KEY `uk_mc_dedup` (`performed_id`,`material_id`,`batch_id`),
  KEY `fk_mc_visit` (`visit_id`),
  KEY `fk_mc_br` (`branch_id`),
  KEY `fk_mc_mat` (`material_id`),
  KEY `fk_mc_batch` (`batch_id`),
  KEY `fk_mc_staff` (`consumed_by`),
  CONSTRAINT `fk_mc_batch` FOREIGN KEY (`batch_id`) REFERENCES `material_batches` (`batch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_mc_br` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_mc_mat` FOREIGN KEY (`material_id`) REFERENCES `materials` (`material_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_mc_ps` FOREIGN KEY (`performed_id`) REFERENCES `performed_services` (`performed_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_mc_staff` FOREIGN KEY (`consumed_by`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_mc_visit` FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Tiêu hao vật tư từng ca làm (chống trừ 2 lần)';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `material_consumptions`
--

LOCK TABLES `material_consumptions` WRITE;
/*!40000 ALTER TABLE `material_consumptions` DISABLE KEYS */;
INSERT INTO `material_consumptions` VALUES (1,23,70,1,1,6,1.000,9,'2026-11-12 19:34:06');
/*!40000 ALTER TABLE `material_consumptions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `materials`
--

DROP TABLE IF EXISTS `materials`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `materials` (
  `material_id` bigint NOT NULL AUTO_INCREMENT,
  `material_code` varchar(30) NOT NULL,
  `material_name` varchar(200) NOT NULL,
  `category` varchar(100) NOT NULL COMMENT 'Trám răng, Chỉnh nha, Thuốc tê, Tiêu hao...',
  `unit` varchar(30) NOT NULL COMMENT 'Cây, Hộp, Lọ, Ống...',
  `min_stock_threshold` decimal(12,3) NOT NULL DEFAULT '10.000',
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `medication_id` bigint DEFAULT NULL,
  PRIMARY KEY (`material_id`),
  UNIQUE KEY `uk_mat_code` (`material_code`),
  UNIQUE KEY `uk_materials_medication` (`medication_id`),
  CONSTRAINT `fk_materials_medication` FOREIGN KEY (`medication_id`) REFERENCES `medications` (`medication_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1799 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `materials`
--

LOCK TABLES `materials` WRITE;
/*!40000 ALTER TABLE `materials` DISABLE KEYS */;
INSERT INTO `materials` VALUES (1,'VT-COMP-Z350','Composite đặc 3M Filtek Z350 XT (Màu A2)','Trám răng','Ống',10.000,1,NULL),(2,'VT-COMP-A3','Composite lỏng 3M Filtek Supreme (Màu A3)','Trám răng','Ống',10.000,1,NULL),(3,'VT-TE-SEPTO','Thuốc tê Septanest 1:100.000 (Hộp 50 ống)','Thuốc tê','Hộp',5.000,1,NULL),(4,'VT-MC-KL3M','Bộ mắc cài kim loại tự buộc 3M Unitek','Chỉnh nha','Bộ',5.000,1,NULL),(5,'VT-DC-NITI','Dây cung NiTi chỉnh nha 016','Chỉnh nha','Gói',15.000,1,NULL),(6,'VT-TH-GANG','Găng tay y tế Nitrile không bột (Hộp 100c)','Tiêu hao','Hộp',20.000,1,NULL),(7,'VT-TH-KIM30G','Kim tiêm nha khoa siêu nhỏ 30G (Hộp 100c)','Tiêu hao','Hộp',15.000,1,NULL),(8,'VT-NN-GUTTA','Côn chính Gutta Percha nội nha F1-F3','Nội nha','Hộp',10.000,1,NULL),(9,'VT-PH-ALGIN','Bột lấy dấu răng Alginate Cavex','Phục hình','Gói',12.000,1,NULL),(1023,'MT8-FD550812','Thuốc mô phỏng V8 FD550812','Thuốc','Viên',5.000,1,5),(1784,'PARA1','paracetamol','Thuốc','Viên',10.000,1,6),(1785,'TH-AUG-1G','Augmentin 1g (Amoxicillin + Clavulanic)','Kháng sinh','Viên',30.000,1,7),(1786,'TH-PARA-500','Efferalgan / Paracetamol 500mg','Giảm đau','Viên',50.000,1,8),(1787,'DEMO-MED-001','Paracetamol 500mg','Thuốc','Viên',10.000,1,10),(1788,'DEMO-MED-002','Ibuprofen 200mg','Thuốc','Viên',10.000,1,11),(1789,'DEMO-MED-003','Amoxicillin 500mg','Thuốc','Viên',10.000,1,12),(1790,'DEMO-MED-004','Metronidazole 250mg','Thuốc','Viên',10.000,1,13),(1791,'DEMO-MED-005','Cephalexin 500mg','Thuốc','Viên',10.000,1,14),(1792,'DEMO-MED-006','Cetirizine 10mg','Thuốc','Viên',10.000,1,15),(1793,'DEMO-MED-007','Loratadine 10mg','Thuốc','Viên',10.000,1,16),(1794,'DEMO-MED-008','Vitamin C 500mg','Thuốc','Viên',10.000,1,17),(1795,'DEMO-MED-009','Natri clorid 0,9%','Thuốc','Chai',10.000,1,18),(1796,'DEMO-MED-010','Dung dịch Chlorhexidine 0,12%','Thuốc','Chai',10.000,1,19),(1797,'MED-ALPHA','Alpha Choay 4.2mg','Thuốc','Viên',10.000,1,9),(1798,'01','giảm đau1','Thuốc','Viên',10.000,1,4);
/*!40000 ALTER TABLE `materials` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `medications`
--

DROP TABLE IF EXISTS `medications`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `medications` (
  `medication_id` bigint NOT NULL AUTO_INCREMENT,
  `drug_code` varchar(30) NOT NULL,
  `drug_name` varchar(200) NOT NULL,
  `active_ingredient` varchar(200) DEFAULT NULL,
  `unit` varchar(30) NOT NULL DEFAULT 'Viên',
  `sale_price` decimal(15,2) NOT NULL DEFAULT '0.00',
  `usage_instruction` varchar(255) DEFAULT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `material_id` bigint DEFAULT NULL,
  PRIMARY KEY (`medication_id`),
  UNIQUE KEY `uk_drug_code` (`drug_code`),
  KEY `fk_med_material` (`material_id`),
  CONSTRAINT `fk_med_material` FOREIGN KEY (`material_id`) REFERENCES `materials` (`material_id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=20 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `medications`
--

LOCK TABLES `medications` WRITE;
/*!40000 ALTER TABLE `medications` DISABLE KEYS */;
INSERT INTO `medications` VALUES (4,'01','giảm đau1','giam','Viên',10000.00,'1',1,1798),(5,'TH8-FD550812','Thuốc mô phỏng V8 FD550812',NULL,'Viên',5000.00,NULL,1,1023),(6,'PARA1','paracetamol','amocilin','Viên',0.00,'',1,1784),(7,'MED-AUG1G','Augmentin 1g','Amoxicillin 875mg + Acid Clavulanic 125mg','Viên',25000.00,'Uống sau ăn sáng và tối',1,1785),(8,'MED-PARA500','Efferalgan 500mg','Paracetamol 500mg','Viên',5000.00,'Uống sau ăn khi đau, cách nhau 4-6 giờ',1,1786),(9,'MED-ALPHA','Alpha Choay 4.2mg','Alphachymotrypsin','Viên',4000.00,'Ngậm dưới lưỡi 4 viên/ngày chia 2 lần',1,1797),(10,'DEMO-MED-001','Paracetamol 500mg','Paracetamol 500mg','Viên',0.00,'Dữ liệu kiểm thử danh mục.',1,1787),(11,'DEMO-MED-002','Ibuprofen 200mg','Ibuprofen 200mg','Viên',0.00,'Dữ liệu kiểm thử danh mục.',1,1788),(12,'DEMO-MED-003','Amoxicillin 500mg','Amoxicillin 500mg','Viên',0.00,'Dữ liệu kiểm thử danh mục.',1,1789),(13,'DEMO-MED-004','Metronidazole 250mg','Metronidazole 250mg','Viên',0.00,'Dữ liệu kiểm thử danh mục.',1,1790),(14,'DEMO-MED-005','Cephalexin 500mg','Cephalexin 500mg','Viên',0.00,'Dữ liệu kiểm thử danh mục.',1,1791),(15,'DEMO-MED-006','Cetirizine 10mg','Cetirizine 10mg','Viên',0.00,'Dữ liệu kiểm thử danh mục.',1,1792),(16,'DEMO-MED-007','Loratadine 10mg','Loratadine 10mg','Viên',0.00,'Dữ liệu kiểm thử danh mục.',1,1793),(17,'DEMO-MED-008','Vitamin C 500mg','Acid ascorbic 500mg','Viên',0.00,'Dữ liệu kiểm thử danh mục.',1,1794),(18,'DEMO-MED-009','Natri clorid 0,9%','Natri clorid 0,9%','Chai',0.00,'Dữ liệu kiểm thử danh mục.',1,1795),(19,'DEMO-MED-010','Dung dịch Chlorhexidine 0,12%','Chlorhexidine 0,12%','Chai',0.00,'Dữ liệu kiểm thử danh mục.',1,1796);
/*!40000 ALTER TABLE `medications` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `membership_tiers`
--

DROP TABLE IF EXISTS `membership_tiers`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `membership_tiers` (
  `tier_id` bigint NOT NULL AUTO_INCREMENT,
  `tier_code` varchar(20) NOT NULL,
  `tier_name` varchar(50) NOT NULL,
  `min_total_spent` decimal(15,2) NOT NULL DEFAULT '0.00',
  `discount_percent` decimal(5,2) NOT NULL DEFAULT '0.00',
  `spend_per_point` decimal(15,2) NOT NULL DEFAULT '10000.00',
  `point_value` decimal(15,2) NOT NULL DEFAULT '10.00',
  `display_order` int NOT NULL DEFAULT '0',
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`tier_id`),
  UNIQUE KEY `uk_tier_code` (`tier_code`)
) ENGINE=InnoDB AUTO_INCREMENT=8 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `membership_tiers`
--

LOCK TABLES `membership_tiers` WRITE;
/*!40000 ALTER TABLE `membership_tiers` DISABLE KEYS */;
INSERT INTO `membership_tiers` VALUES (1,'STANDARD','Thành viên mới',0.00,0.00,1000.00,10.00,1,1),(2,'SILVER','Thành viên Bạc',5000000.00,5.00,1000.00,10.00,2,1),(3,'GOLD','Thành viên Vàng',20000000.00,10.00,1000.00,10.00,3,1),(4,'DIAMOND','Kim Cương VIP',50000000.00,15.00,1000.00,100.00,4,1);
/*!40000 ALTER TABLE `membership_tiers` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `nanopix_xray_sync_logs`
--

DROP TABLE IF EXISTS `nanopix_xray_sync_logs`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `nanopix_xray_sync_logs` (
  `sync_log_id` bigint NOT NULL AUTO_INCREMENT,
  `external_study_uid` varchar(100) NOT NULL COMMENT 'UID định danh duy nhất của ca chụp',
  `external_patient_id` varchar(50) DEFAULT NULL,
  `image_url` varchar(500) NOT NULL,
  `sync_status` enum('ERROR','MATCHED','UNMATCHED') NOT NULL,
  `matched_item_id` bigint DEFAULT NULL,
  `matched_profile_id` bigint DEFAULT NULL,
  `is_manual_linked` tinyint(1) NOT NULL DEFAULT '0',
  `linked_by` bigint DEFAULT NULL,
  `captured_at` datetime NOT NULL,
  `sync_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `device_model` varchar(50) DEFAULT NULL,
  `device_serial_number` varchar(100) DEFAULT NULL,
  `error_message` varchar(500) DEFAULT NULL,
  `linked_at` datetime(6) DEFAULT NULL,
  `notes` varchar(500) DEFAULT NULL,
  `raw_patient_name` varchar(100) DEFAULT NULL,
  `tooth_numbers` varchar(50) DEFAULT NULL,
  `branch_id` bigint DEFAULT NULL,
  `matched_visit_id` bigint DEFAULT NULL,
  PRIMARY KEY (`sync_log_id`),
  UNIQUE KEY `uk_nanopix_uid` (`external_study_uid`),
  KEY `fk_npx_item` (`matched_item_id`),
  KEY `FK19hc11ea37h3mk85vhguyokm9` (`linked_by`),
  KEY `idx_nanopix_sync_status` (`sync_status`),
  KEY `idx_nanopix_captured_at` (`captured_at`),
  KEY `idx_nanopix_profile` (`matched_profile_id`),
  KEY `idx_nanopix_visit` (`matched_visit_id`),
  KEY `FK1qgto3akoityx6kngt03icw1p` (`branch_id`),
  CONSTRAINT `FK19hc11ea37h3mk85vhguyokm9` FOREIGN KEY (`linked_by`) REFERENCES `staff_profiles` (`staff_id`),
  CONSTRAINT `FK1qgto3akoityx6kngt03icw1p` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`),
  CONSTRAINT `FK3ab0dv2hrdwf2o6i61e51gfk` FOREIGN KEY (`matched_visit_id`) REFERENCES `visits` (`visit_id`),
  CONSTRAINT `fk_npx_item` FOREIGN KEY (`matched_item_id`) REFERENCES `paraclinical_order_items` (`order_item_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_npx_profile` FOREIGN KEY (`matched_profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Đồng bộ ảnh X-quang NanoPix';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `nanopix_xray_sync_logs`
--

LOCK TABLES `nanopix_xray_sync_logs` WRITE;
/*!40000 ALTER TABLE `nanopix_xray_sync_logs` DISABLE KEYS */;
INSERT INTO `nanopix_xray_sync_logs` VALUES (1,'STUDY-NANOPIX-SEED-001','BN-SEED-01','/uploads/nanopix/sample-xray.png','MATCHED',14,16,1,NULL,'2026-11-12 19:34:05','2026-11-12 19:34:05',NULL,NULL,NULL,NULL,'Ảnh phim X-quang quanh chóp R48 rõ nét','Pham Quoc Bao','48',1,26);
/*!40000 ALTER TABLE `nanopix_xray_sync_logs` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `news_article_likes`
--

DROP TABLE IF EXISTS `news_article_likes`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `news_article_likes` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `news_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_news_user_like` (`news_id`,`user_id`),
  KEY `FKr1mig6t4sjvc77ct3vmw326wu` (`user_id`),
  CONSTRAINT `FKi1bjlm3i1hnlpavufho51x02v` FOREIGN KEY (`news_id`) REFERENCES `news_articles` (`news_id`),
  CONSTRAINT `FKr1mig6t4sjvc77ct3vmw326wu` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `news_article_likes`
--

LOCK TABLES `news_article_likes` WRITE;
/*!40000 ALTER TABLE `news_article_likes` DISABLE KEYS */;
INSERT INTO `news_article_likes` VALUES (1,1,265),(2,1,266);
/*!40000 ALTER TABLE `news_article_likes` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `news_articles`
--

DROP TABLE IF EXISTS `news_articles`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `news_articles` (
  `news_id` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(200) NOT NULL,
  `slug` varchar(250) NOT NULL,
  `summary` varchar(500) DEFAULT NULL,
  `content` longtext NOT NULL,
  `thumbnail` varchar(500) DEFAULT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'DRAFT',
  `created_by` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `published_at` datetime DEFAULT NULL,
  PRIMARY KEY (`news_id`),
  UNIQUE KEY `uk_news_slug` (`slug`),
  KEY `idx_news_status` (`status`),
  KEY `idx_news_published_at` (`published_at`),
  KEY `fk_news_creator` (`created_by`),
  KEY `fk_news_branch` (`branch_id`),
  CONSTRAINT `fk_news_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_news_creator` FOREIGN KEY (`created_by`) REFERENCES `users` (`user_id`) ON DELETE RESTRICT
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Bài viết tin tức nha khoa';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `news_articles`
--

LOCK TABLES `news_articles` WRITE;
/*!40000 ALTER TABLE `news_articles` DISABLE KEYS */;
INSERT INTO `news_articles` VALUES (1,'Hướng dẫn chăm sóc răng miệng đúng cách sau khi nhổ răng khôn','cham-soc-sau-nho-rang-khon-seed','Những lưu ý quan trọng trong 48 giờ đầu giúp vết thương mau lành, tránh viêm ổ răng khô.','<p>Sau tiểu phẫu nhổ răng khôn, bệnh nhân cần cắn chặt gạc vô trùng trong 45 phút, chườm lạnh ngoài má và ăn thức ăn mềm nguội trong 2 ngày đầu.</p>',NULL,'PUBLISHED',1,1,'2026-11-12 19:34:06','2026-11-12 19:34:06','2026-11-12 19:34:06');
/*!40000 ALTER TABLE `news_articles` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `operating_expenses`
--

DROP TABLE IF EXISTS `operating_expenses`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `operating_expenses` (
  `expense_id` bigint NOT NULL AUTO_INCREMENT,
  `expense_code` varchar(30) NOT NULL,
  `branch_id` bigint NOT NULL,
  `category` varchar(100) NOT NULL COMMENT 'Điện nước, Thuê mặt bằng, Lương, Mua vật tư...',
  `amount` decimal(15,2) NOT NULL,
  `expense_date` date NOT NULL,
  `recipient_name` varchar(150) DEFAULT NULL,
  `payment_method` enum('BANK_TRANSFER','CASH') NOT NULL,
  `payroll_period_id` bigint DEFAULT NULL COMMENT 'Khóa ngoại liên kết kỳ lương (tránh hạch toán 2 lần)',
  `description` text NOT NULL,
  `created_by` bigint NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `cancelled_at` datetime(6) DEFAULT NULL,
  `cancelled_reason` varchar(500) DEFAULT NULL,
  `is_cancelled` bit(1) NOT NULL,
  `source_type` enum('MANUAL','PAYROLL','SALARY_ADVANCE') NOT NULL,
  `cancelled_by` bigint DEFAULT NULL,
  `salary_advance_id` bigint DEFAULT NULL,
  `signature_url` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`expense_id`),
  UNIQUE KEY `uk_exp_code` (`expense_code`),
  UNIQUE KEY `uk_exp_payroll` (`payroll_period_id`),
  UNIQUE KEY `uk_exp_advance` (`salary_advance_id`),
  KEY `idx_exp_branch_date` (`branch_id`,`expense_date`),
  KEY `fk_exp_creator` (`created_by`),
  KEY `idx_exp_category` (`category`),
  KEY `idx_exp_source` (`source_type`),
  KEY `FKgajfjryqi4pd3afw71j5jqh4e` (`cancelled_by`),
  CONSTRAINT `fk_exp_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_exp_creator` FOREIGN KEY (`created_by`) REFERENCES `users` (`user_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_exp_payroll` FOREIGN KEY (`payroll_period_id`) REFERENCES `payroll_periods` (`period_id`) ON DELETE SET NULL,
  CONSTRAINT `FKgajfjryqi4pd3afw71j5jqh4e` FOREIGN KEY (`cancelled_by`) REFERENCES `users` (`user_id`),
  CONSTRAINT `FKrqedlbwtdh7fs5jfqf2xvm28t` FOREIGN KEY (`salary_advance_id`) REFERENCES `salary_advances` (`advance_id`)
) ENGINE=InnoDB AUTO_INCREMENT=25 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Chi phí hoạt động theo chi nhánh';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `operating_expenses`
--

LOCK TABLES `operating_expenses` WRITE;
/*!40000 ALTER TABLE `operating_expenses` DISABLE KEYS */;
INSERT INTO `operating_expenses` VALUES (11,'CP1793427347054',1,'Chi phí thuê mặt bằng',5000000.00,'2026-10-31','chủ đất huy','BANK_TRANSFER',NULL,'trả tiền thuê mặt bằng',4,'2026-10-31 13:15:47',NULL,NULL,_binary '\0','MANUAL',NULL,NULL,NULL),(13,'D26B1-CP-TU-SETTLED',1,'Tạm ứng lương',1000000.00,'2026-06-12','Nguyễn Minh An (DEMO tài chính)','BANK_TRANSFER',NULL,'Chi tạm ứng lương cho Nguyễn Minh An (DEMO tài chính) (D26B1-TU-SETTLED) - Lý do: Tạm ứng tháng 6 - sẽ được cấn đủ vào lương',1,'2026-06-12 10:00:00',NULL,NULL,_binary '\0','SALARY_ADVANCE',NULL,7,NULL),(14,'D26B1-CP-LUONG-6',1,'Chi trả lương nhân viên',7000000.00,'2026-06-28','Toàn thể nhân sự - Kỳ 6/2026','BANK_TRANSFER',19,'Thực chi trả bảng lương: DEMO FT32 PAST | Lương tháng 6/2026 (Tổng thực trả: 7000000.00 VNĐ, Đã cấn trừ tạm ứng: 1000000.00 VNĐ)',1,'2026-06-28 10:00:00',NULL,NULL,_binary '\0','PAYROLL',NULL,NULL,NULL),(15,'D26B1-CP-TU-PAID',1,'Tạm ứng lương',1000000.00,'2026-09-14','Nguyễn Minh An (DEMO tài chính)','BANK_TRANSFER',NULL,'Chi tạm ứng lương cho Nguyễn Minh An (DEMO tài chính) (D26B1-TU-PAID) - Lý do: Tạm ứng đã nhận, chờ cấn vào kỳ lương tiếp theo',1,'2026-09-14 10:00:00',NULL,NULL,_binary '\0','SALARY_ADVANCE',NULL,10,NULL),(16,'D26B1-CP-THUCONG',1,'Điện nước',500000.00,'2026-09-15','Nhà cung cấp DEMO','CASH',NULL,'DEMO: chi phí điện nước tháng 9/2026',1,'2026-09-15 08:00:00',NULL,NULL,_binary '\0','MANUAL',NULL,NULL,NULL),(17,'D26B1-CP-HUY',1,'Văn phòng phẩm',200000.00,'2026-09-15','Nhà cung cấp DEMO','CASH',NULL,'DEMO: phiếu nhập nhầm, đã hủy',1,'2026-09-15 08:00:00','2026-09-16 09:00:00.000000','Nhập trùng phiếu chi mẫu',_binary '','MANUAL',1,NULL,NULL),(18,'CP1793456151112',1,'Điện nước & Tiện ích',400000.00,'2026-10-31','chủ nhà','BANK_TRANSFER',NULL,'tien nước',4,'2026-10-31 21:15:51','2026-11-01 17:50:02.374914','1',_binary '','MANUAL',4,NULL,NULL),(19,'CP1793456419885',1,'Tạm ứng lương',200000.00,'2026-10-31','Huy','CASH',NULL,'Chi tạm ứng lương cho Huy (TU1793455653019) - Lý do: tien cơm',4,'2026-10-31 21:20:20',NULL,NULL,_binary '\0','SALARY_ADVANCE',NULL,12,NULL),(20,'CP1793963950025',1,'Tạm ứng lương',400000.00,'2026-11-06','Lễ tân FT07','CASH',NULL,'Chi tạm ứng lương cho Lễ tân FT07 (TU1793887451512) - Lý do: cơm',4,'2026-11-06 18:19:10',NULL,NULL,_binary '\0','SALARY_ADVANCE',NULL,13,NULL),(21,'CP1793972125794',1,'Tạm ứng lương',7000000.00,'2026-11-06','Huy','CASH',NULL,'Chi tạm ứng lương cho Huy (TU1793972121994) - Lý do: ốm',4,'2026-11-06 20:35:26',NULL,NULL,_binary '\0','SALARY_ADVANCE',NULL,14,NULL),(22,'CP1794133480480',1,'Vật tư y tế tiêu hao ngoài kho',230000.00,'2026-11-08','fpt','CASH',NULL,'1',4,'2026-11-08 17:24:40','2026-11-08 17:56:42.249614','1',_binary '','MANUAL',4,NULL,NULL),(23,'PC-VH-SEED-01',2,'Điện nước & Mặt bằng',12000000.00,'2026-11-12','Ban quản lý tòa nhà Láng Hạ','BANK_TRANSFER',NULL,'Thanh toán tiền điện, nước & thuê mặt bằng tháng hiện tại',263,'2026-11-12 19:34:05',NULL,NULL,_binary '\0','MANUAL',NULL,NULL,NULL),(24,'CP1795460795387',498,'Chi phí thuê mặt bằng',10000000.00,'2026-11-24','chủ đất huy','BANK_TRANSFER',NULL,'a',4,'2026-11-24 02:06:35',NULL,NULL,_binary '\0','MANUAL',NULL,NULL,'/uploads/signatures/expense_1795460795387_89a653c9.png');
/*!40000 ALTER TABLE `operating_expenses` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `owner_distribution_items`
--

DROP TABLE IF EXISTS `owner_distribution_items`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `owner_distribution_items` (
  `item_id` bigint NOT NULL AUTO_INCREMENT,
  `amount` decimal(15,2) NOT NULL,
  `note` varchar(255) DEFAULT NULL,
  `percentage` decimal(5,2) DEFAULT NULL,
  `distribution_id` bigint NOT NULL,
  `recipient_staff_id` bigint NOT NULL,
  PRIMARY KEY (`item_id`),
  KEY `FKlkifruqsioaphc2pyb59anu3y` (`distribution_id`),
  KEY `FK3jckdsa99fpet5l1daw69bbmq` (`recipient_staff_id`),
  CONSTRAINT `FK3jckdsa99fpet5l1daw69bbmq` FOREIGN KEY (`recipient_staff_id`) REFERENCES `staff_profiles` (`staff_id`),
  CONSTRAINT `FKlkifruqsioaphc2pyb59anu3y` FOREIGN KEY (`distribution_id`) REFERENCES `owner_distributions` (`distribution_id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `owner_distribution_items`
--

LOCK TABLES `owner_distribution_items` WRITE;
/*!40000 ALTER TABLE `owner_distribution_items` DISABLE KEYS */;
INSERT INTO `owner_distribution_items` VALUES (1,3000.00,NULL,50.00,1,1),(2,1000.00,NULL,50.00,1,4),(3,80000000.00,'Cổ đông sáng lập',100.00,2,9);
/*!40000 ALTER TABLE `owner_distribution_items` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `owner_distributions`
--

DROP TABLE IF EXISTS `owner_distributions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `owner_distributions` (
  `distribution_id` bigint NOT NULL AUTO_INCREMENT,
  `approved_at` datetime(6) DEFAULT NULL,
  `basis_notes` text,
  `created_at` datetime(6) NOT NULL,
  `distributable_amount` decimal(15,2) NOT NULL,
  `distribution_code` varchar(30) NOT NULL,
  `month` int NOT NULL,
  `paid_at` datetime(6) DEFAULT NULL,
  `payment_method` enum('BANK_TRANSFER','CASH') DEFAULT NULL,
  `payment_reference` varchar(100) DEFAULT NULL,
  `rejection_reason` varchar(500) DEFAULT NULL,
  `retained_amount` decimal(15,2) NOT NULL,
  `status` enum('APPROVED','DRAFT','PAID','REJECTED','SUBMITTED') NOT NULL,
  `submitted_at` datetime(6) DEFAULT NULL,
  `total_distributed_amount` decimal(15,2) NOT NULL,
  `year` int NOT NULL,
  `approved_by` bigint DEFAULT NULL,
  `branch_id` bigint DEFAULT NULL,
  `paid_by` bigint DEFAULT NULL,
  `submitted_by` bigint DEFAULT NULL,
  PRIMARY KEY (`distribution_id`),
  UNIQUE KEY `uk_dist_code` (`distribution_code`),
  KEY `idx_dist_month_year` (`month`,`year`),
  KEY `FKefa21agm9nlm3b5dhramjhyou` (`approved_by`),
  KEY `FKgmvxbw81lmoh98v72ai8i64t5` (`branch_id`),
  KEY `FKtpowrfgbfl5mmyaxv685nj8s` (`paid_by`),
  KEY `FKb7m85skrv8n5blu034q18gjl9` (`submitted_by`),
  CONSTRAINT `FKb7m85skrv8n5blu034q18gjl9` FOREIGN KEY (`submitted_by`) REFERENCES `staff_profiles` (`staff_id`),
  CONSTRAINT `FKefa21agm9nlm3b5dhramjhyou` FOREIGN KEY (`approved_by`) REFERENCES `staff_profiles` (`staff_id`),
  CONSTRAINT `FKgmvxbw81lmoh98v72ai8i64t5` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`),
  CONSTRAINT `FKtpowrfgbfl5mmyaxv685nj8s` FOREIGN KEY (`paid_by`) REFERENCES `staff_profiles` (`staff_id`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `owner_distributions`
--

LOCK TABLES `owner_distributions` WRITE;
/*!40000 ALTER TABLE `owner_distributions` DISABLE KEYS */;
INSERT INTO `owner_distributions` VALUES (1,'2026-10-31 21:17:21.667625','2 bác sĩ','2026-10-31 21:06:23.217380',10000.00,'PP1793455583213',10,'2026-10-31 21:17:32.919594','CASH','123',NULL,4000.00,'PAID','2026-10-31 21:06:23.210537',4000.00,2026,3,2,3,3),(2,'2026-11-12 19:52:46.642150','Phân bổ lợi nhuận định kỳ quý','2026-11-12 19:34:06.000000',100000000.00,'PCLN-SEED-01',11,NULL,NULL,NULL,NULL,20000000.00,'APPROVED','2026-11-12 19:34:06.000000',80000000.00,2026,3,1,NULL,12);
/*!40000 ALTER TABLE `owner_distributions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `paraclinical_order_items`
--

DROP TABLE IF EXISTS `paraclinical_order_items`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `paraclinical_order_items` (
  `order_item_id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `service_id` bigint NOT NULL,
  `tooth_numbers` varchar(50) DEFAULT NULL,
  `status` enum('CANCELLED','COMPLETED','IN_PROGRESS','WAITING') NOT NULL,
  `technician_id` bigint DEFAULT NULL,
  `performed_at` datetime DEFAULT NULL,
  `result_summary` text,
  `results_json` json DEFAULT NULL COMMENT 'Giá trị thông số chi tiết của xét nghiệm/X-quang',
  `external_ref_id` varchar(100) DEFAULT NULL COMMENT 'Mã NanoPix UID / Mã barcode Lab',
  `performed_id` bigint DEFAULT NULL,
  PRIMARY KEY (`order_item_id`),
  UNIQUE KEY `UKa3v8ao87pa3p5gnlfeh5e4h1s` (`performed_id`),
  KEY `fk_poi_order` (`order_id`),
  KEY `fk_poi_svc` (`service_id`),
  KEY `fk_poi_tech` (`technician_id`),
  CONSTRAINT `FK1y35gjx19qqx7503s4pu6jglw` FOREIGN KEY (`performed_id`) REFERENCES `performed_services` (`performed_id`),
  CONSTRAINT `fk_poi_order` FOREIGN KEY (`order_id`) REFERENCES `paraclinical_orders` (`order_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_poi_svc` FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_poi_tech` FOREIGN KEY (`technician_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=32 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Chi tiết từng dịch vụ cận lâm sàng';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `paraclinical_order_items`
--

LOCK TABLES `paraclinical_order_items` WRITE;
/*!40000 ALTER TABLE `paraclinical_order_items` DISABLE KEYS */;
INSERT INTO `paraclinical_order_items` VALUES (1,1,7,'r16','WAITING',NULL,NULL,NULL,NULL,NULL,NULL),(2,1,7,'R16','WAITING',NULL,NULL,'Chỉ định 1 chạm nhanh từ bác sĩ khám lâm sàng',NULL,NULL,NULL),(3,2,7,'hàm trên','WAITING',NULL,NULL,NULL,NULL,NULL,NULL),(4,3,7,'hàm trên','COMPLETED',NULL,'2026-11-06 18:45:09','Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL,NULL,40),(5,3,10,'máu','COMPLETED',NULL,'2026-11-06 18:45:08','Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL,NULL,39),(6,3,11,'Toàn hàm','COMPLETED',NULL,'2026-11-06 18:45:12','Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL,NULL,38),(7,4,7,'Toàn hàm','COMPLETED',NULL,'2026-11-06 19:57:35','Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL,NULL,37),(8,4,11,'Toàn hàm','COMPLETED',NULL,'2026-11-06 19:57:33','Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL,NULL,36),(10,5,11,'r4','COMPLETED',NULL,'2026-11-08 22:13:52','Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL,'XQ120491',50),(11,6,7,'Toàn hàm','COMPLETED',NULL,'2026-11-08 22:34:08','Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL,'XQ120492',53),(12,7,7,'Toàn hàm','COMPLETED',NULL,'2026-11-09 22:24:04','Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL,'XQ172749',61),(13,7,10,'Toàn hàm','COMPLETED',NULL,'2026-11-09 22:24:02','Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL,'XQ172750',60),(14,8,16,'48','WAITING',NULL,NULL,NULL,NULL,'XQ-SEED-001',NULL),(15,9,10,'Toàn hàm','COMPLETED',NULL,'2026-11-13 20:08:35','Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL,'XQ136237',71),(16,10,7,'Toàn hàm','COMPLETED',NULL,'2026-11-14 11:51:38','Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL,'XQ197208',72),(17,11,7,'Toàn hàm','WAITING',NULL,NULL,NULL,NULL,'XQ157168',NULL),(18,12,16,'16','COMPLETED',17,'2026-11-22 07:42:41','3 ống tủy răng 16 trám bít đặc, chiều dài chuẩn, vùng quanh chóp sạch không có tiêu xương.',NULL,'XQ-16-001',95),(19,12,16,'16','WAITING',17,NULL,NULL,NULL,'XQ-16-002',NULL),(20,13,16,'36','COMPLETED',18,'2026-11-22 07:52:41','Sâu sát buồng tủy, có vùng thấu quang nhẹ quanh chóp chân gần R36.',NULL,'XQ-36-001',96),(21,14,16,'48','COMPLETED',17,'2026-11-22 07:57:41','Răng 48 mọc lệch ngang 90° sát ống thần kinh răng dưới.',NULL,'XQ-48-001',94),(25,15,5,'25','COMPLETED',NULL,'2026-11-22 09:29:01','Đã hoàn tất đọc phim cận lâm sàng',NULL,'XQ162190',86),(26,16,7,'Toàn, hàm','COMPLETED',NULL,'2026-11-22 10:08:19','Đã hoàn tất đọc phim cận lâm sàng',NULL,'XQ159019',89),(27,14,7,'Toàn, hàm','COMPLETED',NULL,'2026-11-22 11:12:25','Đã hoàn tất đọc phim cận lâm sàng',NULL,'XQ176128',92),(28,17,7,'Toàn, hàm','COMPLETED',NULL,'2026-11-22 14:04:11','Đã hoàn tất đọc phim cận lâm sàng',NULL,'XQ160521',98),(29,17,7,'Toàn, hàm','COMPLETED',NULL,'2026-11-22 14:19:22','Đã hoàn tất đọc phim cận lâm sàng',NULL,'XQ160522',101),(30,18,7,'Toàn hàm','COMPLETED',NULL,'2026-11-25 23:00:08','Đã hoàn tất đọc phim cận lâm sàng',NULL,'XQ146966',106),(31,19,7,'r16','COMPLETED',NULL,'2026-11-28 17:45:55','Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL,'XQ141793',121);
/*!40000 ALTER TABLE `paraclinical_order_items` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `paraclinical_orders`
--

DROP TABLE IF EXISTS `paraclinical_orders`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `paraclinical_orders` (
  `order_id` bigint NOT NULL AUTO_INCREMENT,
  `order_code` varchar(20) NOT NULL,
  `visit_id` bigint NOT NULL,
  `profile_id` bigint NOT NULL,
  `doctor_id` bigint NOT NULL,
  `status` enum('CANCELLED','COMPLETED','IN_PROGRESS','ORDERED') NOT NULL,
  `order_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `completed_at` datetime DEFAULT NULL,
  PRIMARY KEY (`order_id`),
  UNIQUE KEY `uk_pco_code` (`order_code`),
  KEY `fk_pco_visit` (`visit_id`),
  KEY `fk_pco_profile` (`profile_id`),
  KEY `fk_pco_doctor` (`doctor_id`),
  CONSTRAINT `fk_pco_doctor` FOREIGN KEY (`doctor_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_pco_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_pco_visit` FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=20 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Phiếu chỉ định cận lâm sàng';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `paraclinical_orders`
--

LOCK TABLES `paraclinical_orders` WRITE;
/*!40000 ALTER TABLE `paraclinical_orders` DISABLE KEYS */;
INSERT INTO `paraclinical_orders` VALUES (1,'CĐ3500',1,1,1,'ORDERED','2026-10-24 14:25:42',NULL),(2,'CĐ1567',15,15,1,'ORDERED','2026-11-02 22:14:25',NULL),(3,'CĐ9098',16,15,8,'COMPLETED','2026-11-06 18:41:59','2026-11-06 18:45:12'),(4,'CĐ9134',17,2,8,'COMPLETED','2026-11-06 19:57:26','2026-11-06 19:57:35'),(5,'CĐ4358',19,1,8,'COMPLETED','2026-11-08 22:13:15','2026-11-08 22:13:52'),(6,'CĐ3308',21,14,8,'COMPLETED','2026-11-08 22:34:05','2026-11-08 22:34:08'),(7,'CĐ1883',18,15,8,'COMPLETED','2026-11-09 22:23:52','2026-11-09 22:24:04'),(8,'CLS-SEED-01',26,16,9,'ORDERED','2026-11-12 19:34:05',NULL),(9,'CĐ8978',20,2,8,'COMPLETED','2026-11-13 20:08:32','2026-11-13 20:08:35'),(10,'CĐ2291',34,19,8,'COMPLETED','2026-11-14 11:51:19','2026-11-14 11:51:38'),(11,'CĐ6377',36,14,8,'ORDERED','2026-11-16 20:28:26',NULL),(12,'CLS-DEMO-16',50,21,17,'IN_PROGRESS','2026-11-22 07:37:41',NULL),(13,'CLS-DEMO-36',51,22,18,'COMPLETED','2026-11-22 07:37:41','2026-11-22 08:17:41'),(14,'CLS-DEMO-48',52,23,17,'COMPLETED','2026-11-22 07:37:41','2026-11-22 11:12:25'),(15,'CĐ5697',49,20,16,'COMPLETED','2026-11-22 09:27:23','2026-11-22 09:29:01'),(16,'CĐ5268',47,20,16,'COMPLETED','2026-11-22 10:07:52','2026-11-22 10:08:19'),(17,'CĐ1112',57,16,16,'COMPLETED','2026-11-22 14:04:03','2026-11-22 14:19:22'),(18,'CĐ5621',58,4,8,'COMPLETED','2026-11-25 23:00:05','2026-11-25 23:00:08'),(19,'CĐ3318',61,2,8,'COMPLETED','2026-11-28 17:45:47','2026-11-28 17:46:00');
/*!40000 ALTER TABLE `paraclinical_orders` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `paraclinical_result_attachments`
--

DROP TABLE IF EXISTS `paraclinical_result_attachments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `paraclinical_result_attachments` (
  `attachment_id` bigint NOT NULL AUTO_INCREMENT,
  `order_item_id` bigint NOT NULL,
  `file_name` varchar(255) NOT NULL,
  `file_url` varchar(500) NOT NULL,
  `file_type` enum('DICOM','IMAGE','OTHER','PDF') NOT NULL,
  `caption` varchar(255) DEFAULT NULL,
  `uploaded_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`attachment_id`),
  KEY `fk_pra_item` (`order_item_id`),
  CONSTRAINT `fk_pra_item` FOREIGN KEY (`order_item_id`) REFERENCES `paraclinical_order_items` (`order_item_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `paraclinical_result_attachments`
--

LOCK TABLES `paraclinical_result_attachments` WRITE;
/*!40000 ALTER TABLE `paraclinical_result_attachments` DISABLE KEYS */;
INSERT INTO `paraclinical_result_attachments` VALUES (1,14,'xq-r48-can-chóp.png','/uploads/nanopix/sample-xray.png','IMAGE','Phim X-quang quanh chóp R48','2026-11-12 19:34:06'),(2,18,'xray-r16.svg','/images/demo/xray-r16.svg','IMAGE','Phim chóp R16 (sau điều trị tủy)','2026-11-22 08:17:41'),(3,20,'xray-r36.svg','/images/demo/xray-r36.svg','IMAGE','Phim chóp R36 (thấu quang quanh chóp)','2026-11-22 08:17:41'),(4,21,'xray-r48.svg','/images/demo/xray-r48.svg','IMAGE','Phim R48 mọc lệch 90° sát ống thần kinh','2026-11-22 08:17:41'),(5,31,'Phim chụp / Kết quả CLS','/uploads/nanopix/cls_1795862755101_8c9961e3.jpg','IMAGE','Chụp X-quang quanh chóp (Periapical)','2026-11-28 17:45:55');
/*!40000 ALTER TABLE `paraclinical_result_attachments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `patient_documents`
--

DROP TABLE IF EXISTS `patient_documents`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `patient_documents` (
  `document_id` bigint NOT NULL AUTO_INCREMENT,
  `profile_id` bigint NOT NULL,
  `visit_id` bigint DEFAULT NULL,
  `document_type` enum('CONSENT_FORM','ID_CARD','INSURANCE_CARD','OTHER','TREATMENT_CONTRACT') NOT NULL,
  `document_name` varchar(200) NOT NULL,
  `file_url` varchar(500) NOT NULL,
  `file_type` varchar(20) NOT NULL DEFAULT 'PDF',
  `notes` varchar(500) DEFAULT NULL,
  `uploaded_by` bigint DEFAULT NULL,
  `uploaded_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`document_id`),
  KEY `idx_pdoc_profile` (`profile_id`),
  KEY `fk_pdoc_uploader` (`uploaded_by`),
  CONSTRAINT `fk_pdoc_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_pdoc_uploader` FOREIGN KEY (`uploaded_by`) REFERENCES `users` (`user_id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Hồ sơ tài liệu đính kèm & Giấy cam kết scan';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `patient_documents`
--

LOCK TABLES `patient_documents` WRITE;
/*!40000 ALTER TABLE `patient_documents` DISABLE KEYS */;
INSERT INTO `patient_documents` VALUES (1,16,NULL,'CONSENT_FORM','Phiếu cam kết tiểu phẫu nhổ răng khôn','/uploads/clinical_photos/sample-consent.pdf','PDF','Bệnh nhân đã ký xác nhận',262,'2026-11-12 19:34:05');
/*!40000 ALTER TABLE `patient_documents` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `patient_loyalty_wallets`
--

DROP TABLE IF EXISTS `patient_loyalty_wallets`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `patient_loyalty_wallets` (
  `wallet_id` bigint NOT NULL AUTO_INCREMENT,
  `profile_id` bigint NOT NULL,
  `current_points` int NOT NULL DEFAULT '0',
  `total_spent_amount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `last_updated` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`wallet_id`),
  UNIQUE KEY `uk_plw_profile` (`profile_id`),
  CONSTRAINT `fk_plw_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=14 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `patient_loyalty_wallets`
--

LOCK TABLES `patient_loyalty_wallets` WRITE;
/*!40000 ALTER TABLE `patient_loyalty_wallets` DISABLE KEYS */;
INSERT INTO `patient_loyalty_wallets` VALUES (1,1,420,3210000.00,'2026-11-08 22:25:44'),(2,2,1389,3599000.00,'2026-11-19 09:54:17'),(3,15,5795,5885000.00,'2026-11-19 13:01:21'),(4,14,0,1200000.00,'2026-11-09 22:55:43'),(5,16,120,6200000.00,'2026-11-12 19:34:05'),(6,17,30,1800000.00,'2026-11-12 19:34:05'),(7,18,2450,24500000.00,'2026-11-19 14:49:02'),(8,4,35,350000.00,'2026-11-25 23:03:47'),(9,33,90,900000.00,'2026-11-28 16:30:41'),(10,34,60,600000.00,'2026-11-28 16:30:41'),(11,35,45,450000.00,'2026-11-28 16:30:41'),(12,36,240,2400000.00,'2026-11-28 16:30:42'),(13,37,65,650000.00,'2026-11-28 16:30:42');
/*!40000 ALTER TABLE `patient_loyalty_wallets` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `patient_odontograms`
--

DROP TABLE IF EXISTS `patient_odontograms`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `patient_odontograms` (
  `odontogram_id` bigint NOT NULL AUTO_INCREMENT,
  `affected_teeth_count` int NOT NULL,
  `chart_date` date NOT NULL,
  `chart_type` varchar(16) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `created_by_name` varchar(150) DEFAULT NULL,
  `created_by_user_id` bigint DEFAULT NULL,
  `is_deleted` bit(1) NOT NULL,
  `note` text,
  `payload_json` longtext NOT NULL,
  `plan_count` int NOT NULL,
  `status_count` int NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `updated_by_name` varchar(150) DEFAULT NULL,
  `updated_by_user_id` bigint DEFAULT NULL,
  `profile_id` bigint NOT NULL,
  `visit_id` bigint DEFAULT NULL,
  PRIMARY KEY (`odontogram_id`),
  KEY `idx_odontogram_profile_date` (`profile_id`,`is_deleted`,`chart_date`,`created_at`),
  KEY `idx_odontogram_visit` (`visit_id`),
  CONSTRAINT `FK65kfahebwkhwd266swmediime` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`),
  CONSTRAINT `FKbo6birm8vlvo09yh24ax8xxlj` FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `patient_odontograms`
--

LOCK TABLES `patient_odontograms` WRITE;
/*!40000 ALTER TABLE `patient_odontograms` DISABLE KEYS */;
INSERT INTO `patient_odontograms` VALUES (1,16,'2026-11-28','ADULT','2026-11-28 17:26:22.782914','BS.CKI Nguyễn Minh Khang',281,_binary '\0','','{\"version\":1,\"chartType\":\"ADULT\",\"notation\":\"FDI\",\"diseases\":[{\"Diseaseid\":\"105\",\"Teethid\":\"2\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"3\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"5\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"6\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"7\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"8\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"9\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"10\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"11\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"12\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"13\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"14\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"15\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"16\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"17\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"4\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1}],\"adultDiseases\":[{\"Diseaseid\":\"105\",\"Teethid\":\"2\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"3\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"5\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"6\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"7\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"8\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"9\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"10\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"11\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"12\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"13\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"14\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"15\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"16\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"17\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"4\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1}],\"childDiseases\":[],\"summary\":{\"statusCount\":16,\"planCount\":0,\"affectedTeethCount\":16}}',0,16,'2026-11-28 17:26:28.849884','BS.CKI Nguyễn Minh Khang',281,40,69),(2,16,'2026-11-28','ADULT','2026-11-28 17:26:36.725693','BS.CKI Nguyễn Minh Khang',281,_binary '\0','','{\"version\":1,\"chartType\":\"ADULT\",\"notation\":\"FDI\",\"diseases\":[{\"Diseaseid\":\"105\",\"Teethid\":\"35\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"32\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"31\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"30\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"29\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"28\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"27\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"26\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"25\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"24\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"23\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"22\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"21\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"20\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"19\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"18\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1}],\"adultDiseases\":[{\"Diseaseid\":\"105\",\"Teethid\":\"35\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"32\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"31\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"30\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"29\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"28\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"27\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"26\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"25\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"24\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"23\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"22\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"21\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"20\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"19\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1},{\"Diseaseid\":\"105\",\"Teethid\":\"18\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1}],\"childDiseases\":[],\"summary\":{\"statusCount\":16,\"planCount\":0,\"affectedTeethCount\":16}}',0,16,NULL,NULL,NULL,40,69),(3,1,'2026-11-28','ADULT','2026-11-28 17:46:49.421569','admin1',4,_binary '\0','','{\"version\":1,\"chartType\":\"ADULT\",\"notation\":\"FDI\",\"diseases\":[{\"Diseaseid\":\"44\",\"Teethid\":\"2\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1}],\"adultDiseases\":[{\"Diseaseid\":\"44\",\"Teethid\":\"2\",\"Type\":1,\"Part\":\"face\",\"Treat\":\"treatment for teeth\",\"Note\":\"\",\"Classification\":1}],\"childDiseases\":[],\"summary\":{\"statusCount\":1,\"planCount\":0,\"affectedTeethCount\":1}}',0,1,NULL,NULL,NULL,2,61);
/*!40000 ALTER TABLE `patient_odontograms` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `patient_profiles`
--

DROP TABLE IF EXISTS `patient_profiles`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `patient_profiles` (
  `profile_id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint DEFAULT NULL,
  `previous_user_id` bigint DEFAULT NULL COMMENT 'Tài khoản quản lý trước khi tách tài khoản riêng (FT36)',
  `separated_at` datetime DEFAULT NULL COMMENT 'Thời điểm tách sang tài khoản riêng (SCR-36.3)',
  `patient_code` varchar(20) NOT NULL COMMENT 'Mã BN: BN000123',
  `full_name` varchar(100) NOT NULL,
  `dob` date DEFAULT NULL,
  `gender` varchar(20) NOT NULL,
  `phone_number` varchar(20) NOT NULL COMMENT 'R1: Không UNIQUE (cha mẹ dùng cho con)',
  `address` varchar(255) NOT NULL,
  `avatar_url` varchar(500) DEFAULT NULL,
  `id_card_number` varchar(20) DEFAULT NULL COMMENT 'CCCD',
  `health_insurance_number` varchar(20) DEFAULT NULL COMMENT 'Số thẻ BHYT',
  `guardian_name` varchar(100) DEFAULT NULL,
  `guardian_phone` varchar(20) DEFAULT NULL,
  `guardian_relationship` varchar(50) DEFAULT NULL,
  `has_allergies` tinyint(1) DEFAULT NULL,
  `allergy_details` varchar(1000) DEFAULT NULL,
  `has_cardiovascular_disease` tinyint(1) DEFAULT NULL,
  `cardiovascular_details` varchar(1000) DEFAULT NULL,
  `has_underlying_disease` tinyint(1) DEFAULT NULL,
  `underlying_disease_details` varchar(1000) DEFAULT NULL,
  `medical_history_completed` tinyint(1) NOT NULL DEFAULT '0',
  `preferred_branch_id` bigint NOT NULL,
  `is_default` tinyint(1) NOT NULL DEFAULT '0',
  `membership_tier_id` bigint DEFAULT NULL,
  `deposit_balance` decimal(15,2) NOT NULL DEFAULT '0.00' COMMENT 'Số dư tiền gửi tạm ứng',
  `customer_source` varchar(100) DEFAULT NULL COMMENT 'Facebook, Google, Người quen...',
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`profile_id`),
  UNIQUE KEY `uk_patient_code` (`patient_code`),
  UNIQUE KEY `uk_patient_id_card` (`id_card_number`),
  KEY `idx_patient_phone` (`phone_number`),
  KEY `idx_patient_user` (`user_id`),
  KEY `fk_pp_prev_user` (`previous_user_id`),
  KEY `fk_pp_branch` (`preferred_branch_id`),
  KEY `fk_pp_tier` (`membership_tier_id`),
  CONSTRAINT `fk_pp_branch` FOREIGN KEY (`preferred_branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_pp_prev_user` FOREIGN KEY (`previous_user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_pp_tier` FOREIGN KEY (`membership_tier_id`) REFERENCES `membership_tiers` (`tier_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_pp_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=44 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Hồ sơ bệnh nhân';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `patient_profiles`
--

LOCK TABLES `patient_profiles` WRITE;
/*!40000 ALTER TABLE `patient_profiles` DISABLE KEYS */;
INSERT INTO `patient_profiles` VALUES (1,1,NULL,NULL,'BN-MAU-01','Bệnh nhân mẫu 1','1995-01-01','Nam','0900000001','Địa chỉ mẫu 1',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,1,0,1,0.00,NULL,'ACTIVE','2026-10-22 10:23:53','2026-11-08 22:22:08'),(2,8,NULL,NULL,'BN-TEST-02','Hoàng Huy','2003-01-01','Nam','0444444444','địa chỉ 2',NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,0,NULL,0,NULL,1,1,1,1,0.00,NULL,'ACTIVE','2026-10-26 15:37:38','2026-11-28 17:45:17'),(3,NULL,NULL,NULL,'BNFT0701','An Lịch Hẹn','1993-01-10','Nam','0907700101','Dữ liệu thử FT07',NULL,NULL,NULL,NULL,NULL,NULL,1,'Dị ứng penicillin',NULL,NULL,0,NULL,1,1,0,NULL,0.00,NULL,'ACTIVE','2026-10-28 19:50:39','2026-10-28 19:50:39'),(4,NULL,NULL,NULL,'BNFT0702','Bình Chờ Xác Nhận','1989-03-15','Nữ','0907700102','Dữ liệu thử FT07',NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,NULL,NULL,1,'Tăng huyết áp',1,1,0,1,0.00,NULL,'ACTIVE','2026-10-28 19:50:39','2026-11-25 23:03:47'),(5,NULL,NULL,NULL,'BNFT0703','Chi Trùng Tên','1998-05-20','Nữ','0907700103','Dữ liệu thử FT07',NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,1,NULL,0,NULL,1,1,0,NULL,0.00,NULL,'ACTIVE','2026-10-28 19:50:39','2026-11-20 12:38:35'),(6,NULL,NULL,NULL,'BNFT0704','Chi Trùng Tên','2001-09-11','Nữ','0907700103','Dữ liệu thử FT07',NULL,NULL,NULL,NULL,NULL,NULL,1,'Dị ứng latex',NULL,NULL,0,NULL,1,1,0,NULL,0.00,NULL,'ACTIVE','2026-10-28 19:50:39','2026-10-28 19:50:39'),(7,NULL,NULL,NULL,'BNFT0705','Dũng Lịch Hủy','1980-01-06','Nam','0907700105','Dữ liệu thử FT07',NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,NULL,NULL,0,NULL,1,1,0,NULL,0.00,NULL,'ACTIVE','2026-10-28 19:50:39','2026-10-28 19:50:39'),(8,NULL,NULL,NULL,'BNFT0706','Em Lỡ Hẹn','1996-07-13','Nữ','0907700106','Dữ liệu thử FT07',NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,NULL,NULL,0,NULL,1,1,0,NULL,0.00,NULL,'ACTIVE','2026-10-28 19:50:39','2026-10-28 19:50:39'),(9,NULL,NULL,NULL,'BNFT0707','Giang Hẹn Ngày Mai','1990-12-22','Nữ','0907700107','Dữ liệu thử FT07',NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,NULL,NULL,0,NULL,1,1,0,NULL,0.00,NULL,'ACTIVE','2026-10-28 19:50:39','2026-10-28 19:50:39'),(10,NULL,NULL,NULL,'BNFT0708','Hải Đã Có Lượt','1985-02-19','Nam','0907700108','Dữ liệu thử FT07',NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,NULL,NULL,0,NULL,1,1,0,NULL,0.00,NULL,'ACTIVE','2026-10-28 19:50:39','2026-10-28 19:50:39'),(11,NULL,NULL,NULL,'BNFT0709','Khánh Hồ Sơ Khóa','1986-06-09','Nam','0907700109','Dữ liệu thử FT07',NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,NULL,NULL,0,NULL,1,1,0,NULL,0.00,NULL,'INACTIVE','2026-10-28 19:50:39','2026-10-28 19:50:39'),(12,NULL,NULL,NULL,'BNFT0710','Lan Đã Check-in','1994-04-24','Nữ','0907700110','Dữ liệu thử FT07',NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,NULL,NULL,0,NULL,1,1,0,NULL,0.00,NULL,'ACTIVE','2026-10-28 19:50:39','2026-10-28 19:50:39'),(13,NULL,NULL,NULL,'BNFT0711','Minh Khác Chi Nhánh','1992-08-18','Nam','0907700111','Dữ liệu thử FT07',NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,NULL,NULL,0,NULL,1,2,0,NULL,0.00,NULL,'ACTIVE','2026-10-28 19:50:39','2026-10-28 19:50:39'),(14,5,NULL,NULL,'BNC84AA3F701AC4AC1','Huy Hoang Quang','2018-11-23','Nam','01111111111','hòa lạc',NULL,'012004001234',NULL,'patient1','01111111111','con',0,'',0,NULL,0,NULL,1,1,0,1,163000.00,NULL,'ACTIVE','2026-10-29 10:22:28','2026-11-09 22:55:43'),(15,203,NULL,NULL,'BN1793622378551262','Hoàng Quang Huy','2003-11-06','Nam','0394151684','hanoi',NULL,NULL,NULL,NULL,NULL,NULL,0,'',1,NULL,0,NULL,1,1,1,2,100000.00,NULL,'ACTIVE','2026-11-02 19:26:19','2026-11-19 13:01:18'),(16,265,NULL,NULL,'BN-SEED-01','Phạm Quốc Bảo','1992-06-12','Nam','0918000101','128 Nguyễn Thị Minh Khai, Quận 1, TP.HCM',NULL,NULL,NULL,NULL,NULL,NULL,0,'Không dị ứng thuốc',NULL,NULL,0,'Không',1,1,1,2,500000.00,'Google','ACTIVE','2026-11-12 19:34:05','2026-11-12 19:34:05'),(17,266,NULL,NULL,'BN-SEED-02','Lê Hoàng Phương Thảo','1998-11-25','Nữ','0918000102','45 Láng Hạ, Đống Đa, Hà Nội',NULL,NULL,NULL,NULL,NULL,NULL,1,'Dị ứng nhẹ Penicillin',NULL,NULL,0,'Không',1,2,1,1,0.00,'Facebook','ACTIVE','2026-11-12 19:34:05','2026-11-12 19:34:05'),(18,267,NULL,NULL,'BN-SEED-03','Trần Đức Minh','1988-03-19','Nam','0918000103','12 Nguyễn Chí Thanh, Đống Đa, Hà Nội',NULL,NULL,NULL,NULL,NULL,NULL,0,'Không',NULL,NULL,0,'Không',1,2,1,3,1000000.00,'Giới thiệu','ACTIVE','2026-11-12 19:34:05','2026-11-12 19:34:05'),(19,268,NULL,NULL,'BN1794630795130455','hạnh phạm','2003-10-16','Nữ','0888888888','123',NULL,NULL,NULL,NULL,NULL,NULL,0,'',0,NULL,0,NULL,1,1,1,NULL,0.00,NULL,'ACTIVE','2026-11-14 11:33:15','2026-11-14 11:51:14'),(20,5,NULL,NULL,'BN1795157031783803','patient1','2004-06-20','Nam','0111111111','123',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,0,1,0,NULL,0.00,NULL,'ACTIVE','2026-11-20 13:43:52','2026-11-20 13:43:52'),(21,273,NULL,NULL,'BN-2026-016','Nguyễn Minh Tuấn','1993-05-12','Nam','0904221816','120 Nguyễn Trãi, Quận 1, TP.HCM',NULL,NULL,NULL,NULL,NULL,NULL,0,'Không dị ứng thuốc',NULL,NULL,0,'Không bệnh nền',1,1,1,NULL,0.00,'Giới thiệu','ACTIVE','2026-11-22 08:16:14','2026-11-22 08:16:14'),(22,274,NULL,NULL,'BN-2026-036','Trần Thu Hà','1996-08-24','Nữ','0912785036','45 Võ Văn Tần, Quận 3, TP.HCM',NULL,NULL,NULL,NULL,NULL,NULL,0,'Không dị ứng thuốc',NULL,NULL,0,'Không bệnh nền',1,1,1,NULL,0.00,'Giới thiệu','ACTIVE','2026-11-22 08:16:14','2026-11-22 08:16:14'),(23,275,NULL,NULL,'BN-2026-048','Lê Hoàng Nam','1995-02-18','Nam','0988334048','88 Điện Biên Phủ, Bình Thạnh, TP.HCM',NULL,NULL,NULL,NULL,NULL,NULL,0,'Không dị ứng thuốc',NULL,NULL,0,'Không bệnh nền',1,1,1,NULL,0.00,'Giới thiệu','ACTIVE','2026-11-22 08:16:14','2026-11-22 08:16:14'),(24,276,NULL,NULL,'BN-2026-014','Phạm Thảo Vy','2000-11-02','Nữ','0905141414','19 Phan Xích Long, Phú Nhuận, TP.HCM',NULL,NULL,NULL,NULL,NULL,NULL,0,'Không dị ứng thuốc',NULL,NULL,0,'Không bệnh nền',1,1,1,NULL,0.00,'Giới thiệu','ACTIVE','2026-11-22 08:16:14','2026-11-22 08:16:14'),(28,5,NULL,NULL,'BN1795317816948260','Hoàng Quang Huy','2003-06-22','Nam','0111111111','àd',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,0,1,0,NULL,0.00,NULL,'ACTIVE','2026-11-22 10:23:37','2026-11-22 10:23:37'),(29,5,NULL,NULL,'BN1795598984406331','Hoàng Quang Huy','2014-06-12','Nam','0111111111','hanoi',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,0,1,0,NULL,0.00,NULL,'ACTIVE','2026-11-25 16:29:44','2026-11-25 16:29:44'),(30,5,NULL,NULL,'BN1795599024578896','Hoàng Quang Huy','2011-02-25','Nam','0111111111','hanoi',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,0,1,0,NULL,0.00,NULL,'ACTIVE','2026-11-25 16:30:25','2026-11-25 16:30:25'),(31,5,NULL,NULL,'BN1795622898069886','Hoàng Quang Huy','2010-07-11','Nam','0111111111','hanoi',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,0,1,0,NULL,0.00,NULL,'ACTIVE','2026-11-25 23:08:18','2026-11-25 23:08:18'),(32,5,NULL,NULL,'BN1795623587823529','Hoàng Quang Huy','2013-07-25','Nam','0111111111','hanoi',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,0,1,1,NULL,0.00,NULL,'ACTIVE','2026-11-25 23:19:48','2026-11-25 23:22:39'),(33,287,NULL,NULL,'BNCEE76780','Nguyễn Hoàng Minh','1995-04-12','Nam','0904550001','Thạch Hòa, Thạch Thất, Hà Nội',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,499,1,1,0.00,'Facebook','ACTIVE','2026-11-28 16:29:25','2026-11-28 16:32:44'),(34,NULL,NULL,NULL,'BN960896B4','Trần Thị Thu Hà','1998-08-25','Nữ','0904550002','Tân Xã, Thạch Thất, Hà Nội',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,499,0,1,0.00,'Vãng lai','ACTIVE','2026-11-28 16:29:26','2026-11-28 16:30:41'),(35,NULL,NULL,NULL,'BN07BCAEF7','Phạm Quốc Bảo','1989-11-03','Nam','0904550003','Bình Yên, Thạch Thất, Hà Nội',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,499,0,1,0.00,'Giới thiệu','ACTIVE','2026-11-28 16:29:26','2026-11-28 16:30:41'),(36,NULL,NULL,NULL,'BN8B1FEBFC','Lê Thị Ngọc Ánh','1993-02-17','Nữ','0904550004','Phú Cát, Quốc Oai, Hà Nội',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,499,0,1,0.00,'Website','ACTIVE','2026-11-28 16:29:26','2026-11-28 16:30:42'),(37,NULL,NULL,NULL,'BN58E50481','Đỗ Văn Hùng','2001-06-30','Nam','0904550005','Khu CNC Hòa Lạc, Thạch Thất, Hà Nội',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,499,0,1,0.00,'Google','ACTIVE','2026-11-28 16:29:26','2026-11-28 16:30:42'),(38,288,NULL,NULL,'BN3C11E158','Hoàng Gia Huy','1999-10-15','Nam','0904550006','Thạch Hòa, Thạch Thất, Hà Nội',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,499,1,NULL,0.00,'Website','ACTIVE','2026-11-28 16:38:34','2026-11-28 16:38:34'),(39,NULL,NULL,NULL,'BN1569F21C','ngô trung','2004-07-17','Nam','0987238123','hòa lạc',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,498,0,NULL,0.00,'Vãng lai','ACTIVE','2026-11-28 16:40:16','2026-11-28 16:40:16'),(40,NULL,NULL,NULL,'BN8C479A3E','Hoàng Quang Huy','2004-11-28','Nam','0867239142','',NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,0,NULL,0,NULL,1,499,0,NULL,0.00,'Mạng xã hội','ACTIVE','2026-11-28 17:23:32','2026-11-28 17:25:24'),(41,NULL,NULL,NULL,'BN3DA1A9E8','mỹ lệ','2002-07-20','Nữ','033234112','',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,498,0,NULL,0.00,'Mạng xã hội','INACTIVE','2026-11-28 21:39:07','2026-11-28 21:46:58'),(42,289,NULL,NULL,'BN1795877068045475','my le','2004-07-29','Nữ','033234112','hanoi',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,0,499,1,NULL,0.00,NULL,'INACTIVE','2026-11-28 21:44:28','2026-11-28 21:47:16'),(43,NULL,NULL,NULL,'BN9A527F6A','minh duc','2009-07-28','Nam','0987654321','',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,498,0,NULL,0.00,'Vãng lai','ACTIVE','2026-11-28 21:47:51','2026-11-28 21:47:51');
/*!40000 ALTER TABLE `patient_profiles` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `patient_transfer_requests`
--

DROP TABLE IF EXISTS `patient_transfer_requests`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `patient_transfer_requests` (
  `request_id` bigint NOT NULL AUTO_INCREMENT,
  `attempt_count` int NOT NULL,
  `consumed_at` datetime(6) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `expires_at` datetime(6) NOT NULL,
  `owner_code_hash` varchar(100) NOT NULL,
  `target_code_hash` varchar(100) NOT NULL,
  `target_email` varchar(100) NOT NULL,
  `from_account_id` bigint NOT NULL,
  `profile_id` bigint NOT NULL,
  `target_account_id` bigint DEFAULT NULL,
  PRIMARY KEY (`request_id`),
  KEY `FKqvbfsqo81c9fb1hsbk5pwg203` (`from_account_id`),
  KEY `FKovbjbu448yj3r6orhbdm1dxir` (`profile_id`),
  KEY `FKxxq4qd6qnrslg7ryufm1w4mv` (`target_account_id`),
  CONSTRAINT `FKovbjbu448yj3r6orhbdm1dxir` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`),
  CONSTRAINT `FKqvbfsqo81c9fb1hsbk5pwg203` FOREIGN KEY (`from_account_id`) REFERENCES `users` (`user_id`),
  CONSTRAINT `FKxxq4qd6qnrslg7ryufm1w4mv` FOREIGN KEY (`target_account_id`) REFERENCES `users` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `patient_transfer_requests`
--

LOCK TABLES `patient_transfer_requests` WRITE;
/*!40000 ALTER TABLE `patient_transfer_requests` DISABLE KEYS */;
/*!40000 ALTER TABLE `patient_transfer_requests` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `patient_vouchers`
--

DROP TABLE IF EXISTS `patient_vouchers`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `patient_vouchers` (
  `voucher_id` bigint NOT NULL AUTO_INCREMENT,
  `promotion_id` bigint NOT NULL,
  `profile_id` bigint NOT NULL,
  `voucher_code` varchar(50) NOT NULL,
  `status` enum('AVAILABLE','EXPIRED','USED') NOT NULL,
  `expires_at` datetime NOT NULL,
  `used_at` datetime DEFAULT NULL,
  PRIMARY KEY (`voucher_id`),
  UNIQUE KEY `uk_voucher_code` (`voucher_code`),
  KEY `fk_pv_promo` (`promotion_id`),
  KEY `idx_pv_patient_status` (`profile_id`,`status`),
  CONSTRAINT `fk_pv_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_pv_promo` FOREIGN KEY (`promotion_id`) REFERENCES `promotions` (`promotion_id`) ON DELETE RESTRICT
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `patient_vouchers`
--

LOCK TABLES `patient_vouchers` WRITE;
/*!40000 ALTER TABLE `patient_vouchers` DISABLE KEYS */;
INSERT INTO `patient_vouchers` VALUES (1,3,16,'VC-BN-SEED-01','AVAILABLE','2027-01-11 00:00:00',NULL),(2,3,18,'VC-BN-SEED-03','AVAILABLE','2027-01-11 00:00:00',NULL);
/*!40000 ALTER TABLE `patient_vouchers` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `payment_allocations`
--

DROP TABLE IF EXISTS `payment_allocations`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payment_allocations` (
  `allocation_id` bigint NOT NULL AUTO_INCREMENT,
  `payment_id` bigint NOT NULL COMMENT 'M├ú phiß║┐u thanh to├ín',
  `item_id` bigint DEFAULT NULL COMMENT 'M├ú d├▓ng h├│a ─æãín (NULL nß║┐u ph├ón bß╗ò phß╗Ñ thu)',
  `invoice_id` bigint NOT NULL COMMENT 'M├ú h├│a ─æãín li├¬n quan',
  `allocated_amount` decimal(15,2) NOT NULL COMMENT 'Sß╗æ tiß╗ün ph├ón bß╗ò trong lß║ºn thu n├áy',
  `item_type` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'SERVICE, MEDICINE, SURCHARGE',
  `item_title` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'T├¬n dß╗ïch vß╗Ñ/thuß╗æc/phß╗Ñ thu tß║íi thß╗Øi ─æiß╗âm ph├ón bß╗ò',
  `line_order` int NOT NULL DEFAULT '1' COMMENT 'Thß╗® tß╗▒ ph├ón bß╗ò',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Thß╗Øi ─æiß╗âm ghi nhß║¡n ph├ón bß╗ò',
  `notes` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'Ghi ch├║ th├¬m',
  PRIMARY KEY (`allocation_id`),
  KEY `idx_pa_payment` (`payment_id`),
  KEY `idx_pa_item` (`item_id`),
  KEY `idx_pa_invoice` (`invoice_id`),
  CONSTRAINT `fk_pa_invoice` FOREIGN KEY (`invoice_id`) REFERENCES `invoices` (`invoice_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_pa_item` FOREIGN KEY (`item_id`) REFERENCES `invoice_items` (`item_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_pa_payment` FOREIGN KEY (`payment_id`) REFERENCES `payments` (`payment_id`) ON DELETE RESTRICT
) ENGINE=InnoDB AUTO_INCREMENT=51 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `payment_allocations`
--

LOCK TABLES `payment_allocations` WRITE;
/*!40000 ALTER TABLE `payment_allocations` DISABLE KEYS */;
INSERT INTO `payment_allocations` VALUES (1,22,15,11,200000.00,'SERVICE','Chụp Cephalometric sọ nghiêng',1,'2026-11-01 22:53:44','Phân bổ từ phiếu thu TT20261101-59CC7BDD'),(2,22,16,11,500000.00,'SERVICE','Dịch vụ kiểm thử hóa đơn',1,'2026-11-01 22:53:44','Phân bổ từ phiếu thu TT20261101-59CC7BDD'),(3,27,24,15,160000.00,'SERVICE','testtest1',1,'2026-11-05 20:52:31','Phân bổ từ phiếu thu TT20261105-4F6E83BE'),(4,28,18,13,50000.00,'MEDICINE','giảm đau',1,'2026-11-05 21:54:05','Phân bổ từ phiếu thu TT20261105-696883DF'),(5,29,17,12,200000.00,'MEDICINE','giảm đau',1,'2026-11-05 21:54:55','Phân bổ từ phiếu thu TT20261105-04DCC86C'),(6,30,25,16,500000.00,'SERVICE','Chụp CT ConeBeam 3D khảo sát xương',1,'2026-11-06 20:20:39','Phân bổ từ phiếu thu TT20261106-25B0D6DA'),(7,30,26,16,500000.00,'SERVICE','Chụp CT ConeBeam 3D khảo sát xương',2,'2026-11-06 20:20:39','Phân bổ từ phiếu thu TT20261106-25B0D6DA'),(8,30,27,16,231000.00,'SERVICE','Chụp CT ConeBeam 3D khảo sát xương',3,'2026-11-06 20:20:39','Phân bổ từ phiếu thu TT20261106-25B0D6DA'),(9,32,27,16,200000.00,'SERVICE','Chụp CT ConeBeam 3D khảo sát xương',3,'2026-11-06 21:02:54','Phân bổ từ phiếu thu TT20261106-99468D2C'),(10,34,28,17,500000.00,'SERVICE','Chụp CT ConeBeam 3D khảo sát xương',1,'2026-11-08 16:29:22','Phân bổ từ phiếu thu TT20261108-57E68FCA'),(11,34,29,17,200000.00,'SERVICE','Chụp Cephalometric sọ nghiêng',2,'2026-11-08 16:29:22','Phân bổ từ phiếu thu TT20261108-57E68FCA'),(12,34,30,17,50000.00,'SERVICE','Chụp X-quang quanh chóp (Periapical)',3,'2026-11-08 16:29:22','Phân bổ từ phiếu thu TT20261108-57E68FCA'),(13,34,31,17,200000.00,'SERVICE','Xét nghiệm máu đông (PT/APTT/INR)',4,'2026-11-08 16:29:22','Phân bổ từ phiếu thu TT20261108-57E68FCA'),(14,35,27,16,69000.00,'SERVICE','Chụp CT ConeBeam 3D khảo sát xương',3,'2026-11-08 16:33:02','Phân bổ từ phiếu thu TT20261108-83E87DD2'),(15,36,32,18,5000.00,'SERVICE','Đắp Composite thẩm mỹ & Đánh bóng hoàn tất',1,'2026-11-08 22:22:08','Phân bổ từ phiếu thu TT20261108-68E14D5C'),(16,36,33,18,5000.00,'SERVICE','Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding',2,'2026-11-08 22:22:08','Phân bổ từ phiếu thu TT20261108-68E14D5C'),(17,36,34,18,90000.00,'SERVICE','Chụp Cephalometric sọ nghiêng',3,'2026-11-08 22:22:08','Phân bổ từ phiếu thu TT20261108-68E14D5C'),(18,37,34,18,110000.00,'SERVICE','Chụp Cephalometric sọ nghiêng',3,'2026-11-08 22:25:44','Phân bổ từ phiếu thu TT20261108-CD54F0EF'),(19,39,35,19,100000.00,'SERVICE','nhổ răng số 1',1,'2026-11-08 22:39:52','Phân bổ từ phiếu thu TT20261108-E8C53B2A'),(20,39,36,19,200000.00,'SERVICE','Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding',2,'2026-11-08 22:39:52','Phân bổ từ phiếu thu TT20261108-E8C53B2A'),(21,39,37,19,50000.00,'SERVICE','Chụp X-quang quanh chóp (Periapical)',3,'2026-11-08 22:39:52','Phân bổ từ phiếu thu TT20261108-E8C53B2A'),(22,39,38,19,140000.00,'MEDICINE','Rodogyl',4,'2026-11-08 22:39:52','Phân bổ từ phiếu thu TT20261108-E8C53B2A'),(23,39,39,19,130000.00,'MEDICINE','Nước súc miệng Kin Gingival 0.12%',5,'2026-11-08 22:39:52','Phân bổ từ phiếu thu TT20261108-E8C53B2A'),(24,41,44,22,218428.57,'SERVICE','nhổ răng số 3',1,'2026-11-09 22:55:43','Phân bổ từ phiếu thu TT20261109-C6BB4FCE'),(25,41,45,22,198571.43,'SERVICE','nhổ răng số 2',2,'2026-11-09 22:55:43','Phân bổ từ phiếu thu TT20261109-C6BB4FCE'),(26,42,46,23,1500000.00,'SERVICE','Tiểu phẫu nhổ răng khôn mọc lệch R48',1,'2026-11-12 19:34:05','Phân bổ thu đợt 1'),(27,44,47,24,100000.00,'SERVICE','Xử lý bề mặt men ngà (Etching & Bonding)',1,'2026-11-13 21:14:23','Phân bổ từ phiếu thu TT20261113-E5AFB39B'),(29,46,12,9,20000.00,'MEDICINE','Thuốc mô phỏng V8 FD550812',1,'2026-11-19 09:54:17','Phân bổ từ phiếu thu TT20261119-14F9D38E'),(30,46,13,9,30000.00,'MEDICINE','Thuốc mô phỏng V8 FD550812',1,'2026-11-19 09:54:17','Phân bổ từ phiếu thu TT20261119-14F9D38E'),(34,56,59,27,100000.00,'SERVICE','nhổ răng',1,'2026-11-25 23:03:47','Phân bổ từ phiếu thu TT20261125-872E12EC'),(35,56,60,27,50000.00,'SERVICE','Chụp X-quang quanh chóp (Periapical)',2,'2026-11-25 23:03:47','Phân bổ từ phiếu thu TT20261125-872E12EC'),(36,56,61,27,100000.00,'SERVICE','x-quang',3,'2026-11-25 23:03:47','Phân bổ từ phiếu thu TT20261125-872E12EC'),(37,56,62,27,100000.00,'SERVICE','Khám lâm sàng và giải thích',4,'2026-11-25 23:03:47','Phân bổ từ phiếu thu TT20261125-872E12EC'),(38,57,63,28,450000.00,'SERVICE','TrÃ¡m rÄng tháº©m má»¹ Composite 3M',1,'2026-11-28 16:30:41','Phân bổ từ phiếu thu TT20261128-D40FDB7E'),(39,57,64,28,300000.00,'SERVICE','Láº¥y cao rÄng & ÄÃ¡nh bÃ³ng siÃªu Ã¢m',2,'2026-11-28 16:30:41','Phân bổ từ phiếu thu TT20261128-D40FDB7E'),(40,57,65,28,150000.00,'SERVICE','KhÃ¡m & TÆ° váº¥n tá»ng quÃ¡t',3,'2026-11-28 16:30:41','Phân bổ từ phiếu thu TT20261128-D40FDB7E'),(41,58,66,29,450000.00,'SERVICE','TrÃ¡m rÄng tháº©m má»¹ Composite 3M',1,'2026-11-28 16:30:41','Phân bổ từ phiếu thu TT20261128-D00059FA'),(42,58,67,29,150000.00,'SERVICE','KhÃ¡m & TÆ° váº¥n tá»ng quÃ¡t',2,'2026-11-28 16:30:41','Phân bổ từ phiếu thu TT20261128-D00059FA'),(43,59,68,30,300000.00,'SERVICE','Láº¥y cao rÄng & ÄÃ¡nh bÃ³ng siÃªu Ã¢m',1,'2026-11-28 16:30:41','Phân bổ từ phiếu thu TT20261128-2D2778CB'),(44,59,69,30,150000.00,'SERVICE','KhÃ¡m & TÆ° váº¥n tá»ng quÃ¡t',2,'2026-11-28 16:30:41','Phân bổ từ phiếu thu TT20261128-2D2778CB'),(45,60,70,31,450000.00,'SERVICE','TrÃ¡m rÄng tháº©m má»¹ Composite 3M',1,'2026-11-28 16:30:42','Phân bổ từ phiếu thu TT20261128-06F15B8C'),(46,60,71,31,1800000.00,'SERVICE','Äiá»u trá» tá»§y rÄng hÃ m (Ná»i nha)',2,'2026-11-28 16:30:42','Phân bổ từ phiếu thu TT20261128-06F15B8C'),(47,60,72,31,150000.00,'SERVICE','KhÃ¡m & TÆ° váº¥n tá»ng quÃ¡t',3,'2026-11-28 16:30:42','Phân bổ từ phiếu thu TT20261128-06F15B8C'),(48,61,73,32,100000.00,'SERVICE','HÃ n rÄng sÃ¢u',1,'2026-11-28 16:30:42','Phân bổ từ phiếu thu TT20261128-6C550ECA'),(49,61,74,32,400000.00,'SERVICE','Äiá»u trá» tá»§y rÄng 01 chÃ¢n',2,'2026-11-28 16:30:42','Phân bổ từ phiếu thu TT20261128-6C550ECA'),(50,61,75,32,150000.00,'SERVICE','KhÃ¡m & TÆ° váº¥n tá»ng quÃ¡t',3,'2026-11-28 16:30:42','Phân bổ từ phiếu thu TT20261128-6C550ECA');
/*!40000 ALTER TABLE `payment_allocations` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `payments`
--

DROP TABLE IF EXISTS `payments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payments` (
  `payment_id` bigint NOT NULL AUTO_INCREMENT,
  `payment_code` varchar(20) NOT NULL,
  `invoice_id` bigint DEFAULT NULL COMMENT 'NULL nếu là nạp tiền tạm ứng',
  `profile_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `payment_type` enum('ADVANCE_DEPOSIT','PAYMENT') NOT NULL,
  `payment_method` enum('BANK_TRANSFER','CASH','DEPOSIT_WALLET','POS_CARD') NOT NULL,
  `amount` decimal(15,2) NOT NULL,
  `transaction_ref` varchar(100) DEFAULT NULL,
  `idempotency_key` varchar(100) DEFAULT NULL,
  `notes` varchar(255) DEFAULT NULL,
  `cashier_id` bigint NOT NULL,
  `paid_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `bank_account_id` bigint DEFAULT NULL,
  `bank_bin` varchar(20) DEFAULT NULL,
  `bank_name` varchar(100) DEFAULT NULL,
  `bank_account_number` varchar(50) DEFAULT NULL,
  `bank_account_holder` varchar(150) DEFAULT NULL,
  `expected_transfer_content` varchar(100) DEFAULT NULL,
  `signature_url` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`payment_id`),
  UNIQUE KEY `uk_pmt_code` (`payment_code`),
  UNIQUE KEY `uk_pmt_idempotency` (`idempotency_key`),
  KEY `fk_pmt_inv` (`invoice_id`),
  KEY `fk_pmt_profile` (`profile_id`),
  KEY `fk_pmt_branch` (`branch_id`),
  KEY `fk_pmt_cashier` (`cashier_id`),
  KEY `idx_pmt_transaction_ref` (`transaction_ref`),
  KEY `idx_pmt_bank_account` (`bank_account_id`),
  CONSTRAINT `fk_pmt_bank_account` FOREIGN KEY (`bank_account_id`) REFERENCES `branch_bank_accounts` (`account_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_pmt_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_pmt_cashier` FOREIGN KEY (`cashier_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_pmt_inv` FOREIGN KEY (`invoice_id`) REFERENCES `invoices` (`invoice_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_pmt_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE RESTRICT
) ENGINE=InnoDB AUTO_INCREMENT=62 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Giao dịch thanh toán & Tạm ứng';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `payments`
--

LOCK TABLES `payments` WRITE;
/*!40000 ALTER TABLE `payments` DISABLE KEYS */;
INSERT INTO `payments` VALUES (1,'TU20261024-EBF69079',NULL,1,1,'ADVANCE_DEPOSIT','CASH',500000.00,NULL,'9350333d-6302-4bb8-8b58-b6f15c90b4ea','Test nap tien',1,'2026-10-24 09:46:38',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(3,'TU20261024-3B334E9D',NULL,1,1,'ADVANCE_DEPOSIT','CASH',500000.00,'',NULL,'',2,'2026-10-24 10:26:20',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(5,'TU20261024-A6FB993B',NULL,1,1,'ADVANCE_DEPOSIT','BANK_TRANSFER',500000.00,'123',NULL,'',2,'2026-10-24 11:42:52',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(7,'TT20261024-78461881',3,1,1,'PAYMENT','CASH',500000.00,'tienmat1',NULL,'',2,'2026-10-24 14:02:00',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(8,'TU20261024-2805FB46',NULL,1,1,'ADVANCE_DEPOSIT','CASH',500000.00,'',NULL,'1',2,'2026-10-24 14:04:50',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(9,'TT20261024-BAE41894',3,1,1,'PAYMENT','DEPOSIT_WALLET',500000.00,'',NULL,'',2,'2026-10-24 14:05:03',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(10,'TU20261026-4DA59F47',NULL,1,1,'ADVANCE_DEPOSIT','CASH',100000.00,'100000',NULL,'',2,'2026-10-26 07:22:57',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(11,'TU20261026-02ED54B7',NULL,2,1,'ADVANCE_DEPOSIT','CASH',200000.00,'as','dep-08f410b0-b726-42b2-ad83-496e934e4a63','phim',2,'2026-10-26 09:01:46',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(12,'TU20261026-50C2433B',NULL,2,1,'ADVANCE_DEPOSIT','CASH',300000.00,'ádfasdf','dep-c35d6057-f259-4b60-827e-8e2d07890328','the',2,'2026-10-26 09:27:33',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(13,'TU20261026-1845C281',NULL,2,1,'ADVANCE_DEPOSIT','CASH',100000.00,'1','dep-17ef40a7-edd8-4a50-b54b-6e8d650da846','q',2,'2026-10-26 09:28:17',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(14,'TU20261026-A7EA52B8',NULL,2,1,'ADVANCE_DEPOSIT','CASH',100000.00,'àasfas','dep-a4cebc3c-cc1d-4c36-9de9-8c27fe66edf2','1',2,'2026-10-26 09:34:36',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(15,'TT20261026-1235C99D',4,2,1,'PAYMENT','CASH',200000.00,'','pay-01a1e26e-b15b-42af-801a-244031d69809','12',2,'2026-10-26 09:39:44',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(16,'TT20261026-1067CE7B',4,2,1,'PAYMENT','CASH',210000.00,'quwerq',NULL,'1',2,'2026-10-26 09:54:47',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(17,'TT20261026-5D30EF09',4,2,1,'PAYMENT','DEPOSIT_WALLET',250000.00,'',NULL,'1',2,'2026-10-26 11:19:19',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(18,'TT20261026-E8D733BB',6,2,1,'PAYMENT','DEPOSIT_WALLET',139000.00,'',NULL,'',2,'2026-10-26 11:27:51',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(19,'TU20261026-1C20348D',NULL,2,1,'ADVANCE_DEPOSIT','CASH',500000.00,'qew','dep-2860fefa-e15b-48bb-8e2e-7df48dd4bf9a','1',2,'2026-10-26 11:30:42',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(20,'TU20261028-F6BBE0B0',NULL,2,1,'ADVANCE_DEPOSIT','CASH',500000.00,'','dep-357a4b0f-e99b-4e99-b358-065a88a1bb5a','tạm ứng',3,'2026-10-28 15:12:24',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(21,'TT20261028-C5BDC3D7',7,2,1,'PAYMENT','CASH',100000.00,'','pay-f3ed2bc7-b1d2-413b-8d2e-96380c9d6cd3','1',3,'2026-10-28 15:12:55',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(22,'TT20261101-59CC7BDD',11,2,1,'PAYMENT','CASH',700000.00,'1-11-2026:test1','PAY-1793548401519-IUKTRC','',3,'2026-11-01 22:53:44',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(23,'TU20261105-89D93F3A',NULL,15,1,'ADVANCE_DEPOSIT','CASH',100000.00,'','dep-5a0cf73a-51fd-4e74-9623-b7d98974f3be','',3,'2026-11-05 10:53:20',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(24,'TU20261105-5B6885FA',NULL,15,1,'ADVANCE_DEPOSIT','CASH',400000.00,'','dep-0d37b9f3-92f2-4a2e-9542-28873a8cd5a7','',3,'2026-11-05 10:53:37',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(25,'TU20261105-4866B8FC',NULL,15,1,'ADVANCE_DEPOSIT','CASH',300000.00,'','dep-70c638c5-59ac-40c4-b9f7-b7ed179605bc','',3,'2026-11-05 10:54:06',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(26,'TU20261105-CCC22431',NULL,2,1,'ADVANCE_DEPOSIT','CASH',120000.00,'','DEP-1793850974302-WUHMYF','',3,'2026-11-05 10:56:48',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(27,'TT20261105-4F6E83BE',15,15,1,'PAYMENT','CASH',160000.00,'','pay-51d1ecf1-2085-48e8-8a21-4a56a8f9f327','',3,'2026-11-05 20:52:31',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(28,'TT20261105-696883DF',13,2,1,'PAYMENT','CASH',50000.00,'','pay-f61c1bd7-0097-484d-9ca1-011291be891f','',3,'2026-11-05 21:54:05',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(29,'TT20261105-04DCC86C',12,2,1,'PAYMENT','CASH',200000.00,'','pay-4d4ef327-f401-4aed-8779-092e9b87c02f','',3,'2026-11-05 21:54:55',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(30,'TT20261106-25B0D6DA',16,2,1,'PAYMENT','DEPOSIT_WALLET',1231000.00,'','PAY-1793971229174-GMNHHP','',3,'2026-11-06 20:20:39',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(31,'TU20261106-9033E3F4',NULL,2,1,'ADVANCE_DEPOSIT','CASH',200000.00,'','dep-e22e2b39-421e-4586-8934-792364f51296','',3,'2026-11-06 21:02:41',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(32,'TT20261106-99468D2C',16,2,1,'PAYMENT','DEPOSIT_WALLET',200000.00,'','PAY-1793973766361-L42NX4','',3,'2026-11-06 21:02:54',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(33,'TU20261108-FC93BFD5',NULL,15,1,'ADVANCE_DEPOSIT','CASH',150000.00,'','DEP-1794130131159-NT0M66','',3,'2026-11-08 16:29:02',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(34,'TT20261108-57E68FCA',17,15,1,'PAYMENT','DEPOSIT_WALLET',950000.00,'','PAY-1794130150064-2CRCD0','',3,'2026-11-08 16:29:22',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(35,'TT20261108-83E87DD2',16,2,1,'PAYMENT','CASH',69000.00,'','QP-1794130371546-TS3TBQ','',3,'2026-11-08 16:33:02',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(36,'TT20261108-68E14D5C',18,1,1,'PAYMENT','DEPOSIT_WALLET',100000.00,'','PAY-1794151320452-XARP9L','',2,'2026-11-08 22:22:08',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(37,'TT20261108-CD54F0EF',18,1,1,'PAYMENT','POS_CARD',110000.00,'','QP-1794151535417-0EFM4R','',2,'2026-11-08 22:25:44',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(38,'TU20261108-316D9D73',NULL,14,1,'ADVANCE_DEPOSIT','CASH',1000000.00,'','DEP-1794152365125-NBYO3L','',2,'2026-11-08 22:39:41',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(39,'TT20261108-E8C53B2A',19,14,1,'PAYMENT','DEPOSIT_WALLET',620000.00,'','PAY-1794152388253-M560W8','',2,'2026-11-08 22:39:52',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(40,'TU20261109-4B198D95',NULL,14,1,'ADVANCE_DEPOSIT','CASH',200000.00,'','dep-c5b6ff9c-65d1-4fd1-8597-bf992413d219','',2,'2026-11-09 22:46:49',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(41,'TT20261109-C6BB4FCE',22,14,1,'PAYMENT','DEPOSIT_WALLET',417000.00,'','PAY-1794239724023-MCZNQJ','',2,'2026-11-09 22:55:43',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(42,'PT-SEED-001',23,16,1,'PAYMENT','BANK_TRANSFER',1500000.00,'FT261110001','IDEMP-PT-SEED-001','Thu tiền đợt 1 hóa đơn HD-SEED-001',12,'2026-11-12 19:34:05',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(43,'TU20261113-69A687C2',NULL,15,1,'ADVANCE_DEPOSIT','CASH',100000.00,'','DEP-1794579236133-LZRJ2C','',3,'2026-11-13 21:14:08',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(44,'TT20261113-E5AFB39B',24,15,1,'PAYMENT','CASH',100000.00,'','PAY-1794579257357-QM2F56','',3,'2026-11-13 21:14:23',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(46,'TT20261119-14F9D38E',9,2,1,'PAYMENT','BANK_TRANSFER',50000.00,'','pay-84e99790-38d9-4277-92f9-9244f5458646','',3,'2026-11-19 09:54:17',6,'970422','MBBank (Quân đội)','0394151684','HOANG QUANG HUY','HDT20261028C5FF93E9 TT318923',NULL),(50,'TT20261119-738522C1',NULL,15,1,'PAYMENT','CASH',1190000.00,NULL,'INST-1795068059614-F61O1TFU','[KHDT: KHDT37902711]',3,'2026-11-19 13:01:03',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(51,'TT20261119-0EF32E80',NULL,15,1,'PAYMENT','CASH',15000.00,NULL,'INST-1795068065755-NX573WMY','[KHDT: KHDT54213149]',3,'2026-11-19 13:01:07',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(52,'TT20261119-D9FE17E0',NULL,15,1,'PAYMENT','CASH',160000.00,NULL,'INST-1795068069138-OJ99XVBQ','[KHDT: KHDT66946961]',3,'2026-11-19 13:01:10',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(53,'TT20261119-8E446865',NULL,15,1,'PAYMENT','CASH',500000.00,NULL,'INST-1795068072455-I1EPY8FD','[KHDT: KHDT66328306]',3,'2026-11-19 13:01:13',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(54,'TT20261119-0CAF3DE1',NULL,15,1,'PAYMENT','CASH',2550000.00,NULL,'INST-1795068076629-YQ9ILBFM','[KHDT: KHDT65479252]',3,'2026-11-19 13:01:18',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(55,'TT20261119-CA6C495E',NULL,15,1,'PAYMENT','CASH',160000.00,NULL,'INST-1795068080033-OLIF2IL0','[KHDT: KHDT32676519]',3,'2026-11-19 13:01:21',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(56,'TT20261125-872E12EC',27,4,1,'PAYMENT','BANK_TRANSFER',350000.00,'','pay-1cd741ab-090e-43be-be51-bd4a36af9fd6','',3,'2026-11-25 23:03:47',6,'970422','MBBank (Quân đội)','0394151684','HOANG QUANG HUY','HD202611255BC07128 TT283907','/uploads/signatures/payment_1795622627101_8ba7f0cb.png'),(57,'TT20261128-D40FDB7E',28,33,499,'PAYMENT','CASH',900000.00,NULL,'CN04-PAY-28','Thu đủ viện phí tại quầy Cơ sở Hòa Lạc',29,'2026-11-28 16:30:41',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(58,'TT20261128-D00059FA',29,34,499,'PAYMENT','BANK_TRANSFER',600000.00,NULL,'CN04-PAY-29','Thu đủ viện phí tại quầy Cơ sở Hòa Lạc',29,'2026-11-28 16:30:41',7,'970422','MBBank (Quân đội)','0394151684','NHA KHOA CUONG VIET','HD20261128-BE469725 TTPAY-29',NULL),(59,'TT20261128-2D2778CB',30,35,499,'PAYMENT','CASH',450000.00,NULL,'CN04-PAY-30','Thu đủ viện phí tại quầy Cơ sở Hòa Lạc',29,'2026-11-28 16:30:41',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(60,'TT20261128-06F15B8C',31,36,499,'PAYMENT','BANK_TRANSFER',2400000.00,NULL,'CN04-PAY-31','Thu đủ viện phí tại quầy Cơ sở Hòa Lạc',29,'2026-11-28 16:30:42',7,'970422','MBBank (Quân đội)','0394151684','NHA KHOA CUONG VIET','HD20261128-C030BAFA TTPAY-31',NULL),(61,'TT20261128-6C550ECA',32,37,499,'PAYMENT','CASH',650000.00,NULL,'CN04-PAY-32','Thu đủ viện phí tại quầy Cơ sở Hòa Lạc',29,'2026-11-28 16:30:42',NULL,NULL,NULL,NULL,NULL,NULL,NULL);
/*!40000 ALTER TABLE `payments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `payroll_items`
--

DROP TABLE IF EXISTS `payroll_items`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payroll_items` (
  `item_id` bigint NOT NULL AUTO_INCREMENT,
  `period_id` bigint NOT NULL,
  `staff_id` bigint NOT NULL,
  `base_salary` decimal(15,2) NOT NULL DEFAULT '0.00',
  `actual_work_days` decimal(5,2) NOT NULL DEFAULT '0.00',
  `actual_base_salary` decimal(15,2) NOT NULL DEFAULT '0.00',
  `total_commission` decimal(15,2) NOT NULL DEFAULT '0.00',
  `total_allowance` decimal(15,2) NOT NULL DEFAULT '0.00',
  `net_salary` decimal(15,2) NOT NULL DEFAULT '0.00',
  `payment_status` enum('PAID','UNPAID') NOT NULL,
  `advance_allocated_amount` decimal(15,2) NOT NULL,
  `bonus_amount` decimal(15,2) NOT NULL,
  `deduction_amount` decimal(15,2) NOT NULL,
  `note` varchar(500) DEFAULT NULL,
  `remaining_payable` decimal(15,2) NOT NULL,
  `period_month` int NOT NULL,
  `period_year` int NOT NULL,
  `assessable_income` decimal(15,2) NOT NULL,
  `dependent_deduction_amount` decimal(15,2) NOT NULL,
  `gross_salary` decimal(15,2) NOT NULL,
  `insurance_employee_deduction` decimal(15,2) NOT NULL,
  `insurance_employer_amount` decimal(15,2) NOT NULL,
  `non_taxable_income` decimal(15,2) NOT NULL,
  `personal_deduction_amount` decimal(15,2) NOT NULL,
  `pit_amount` decimal(15,2) NOT NULL,
  `tax_calculation_detail` varchar(1000) DEFAULT NULL,
  `tax_policy_code` varchar(50) DEFAULT NULL,
  `taxable_income` decimal(15,2) NOT NULL,
  `insurance_base_salary_snapshot` decimal(15,2) DEFAULT NULL,
  `insurance_basis_note` varchar(500) DEFAULT NULL,
  `insurance_employee_rate_snapshot` decimal(5,2) DEFAULT NULL,
  `insurance_employer_rate_snapshot` decimal(5,2) DEFAULT NULL,
  `insurance_participation_status` enum('EXEMPT','PARTICIPATING','UNVERIFIED') DEFAULT NULL,
  `pit_calculation_method` varchar(60) DEFAULT NULL,
  `pit_schedule_snapshot` varchar(120) DEFAULT NULL,
  PRIMARY KEY (`item_id`),
  UNIQUE KEY `uk_pi_staff` (`period_id`,`staff_id`),
  UNIQUE KEY `uk_payroll_item_staff_month_year` (`staff_id`,`period_month`,`period_year`),
  CONSTRAINT `fk_pi_period` FOREIGN KEY (`period_id`) REFERENCES `payroll_periods` (`period_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_pi_staff` FOREIGN KEY (`staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT
) ENGINE=InnoDB AUTO_INCREMENT=71 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Chi tiết lương từng nhân viên';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `payroll_items`
--

LOCK TABLES `payroll_items` WRITE;
/*!40000 ALTER TABLE `payroll_items` DISABLE KEYS */;
INSERT INTO `payroll_items` VALUES (17,19,7,8000000.00,0.00,8000000.00,0.00,0.00,8000000.00,'PAID',1000000.00,0.00,0.00,'DEMO: lương tháng cố định 8 triệu; ngày công 0 là dữ liệu mẫu, không giảm lương.',7000000.00,6,2026,0.00,0.00,0.00,0.00,0.00,0.00,0.00,0.00,NULL,NULL,0.00,NULL,NULL,NULL,NULL,NULL,NULL,NULL),(18,20,7,8000000.00,0.00,8000000.00,0.00,0.00,8000000.00,'UNPAID',0.00,0.00,0.00,'DEMO: lương tháng cố định 8 triệu; ngày công 0 là dữ liệu mẫu, không giảm lương.',8000000.00,7,2026,0.00,0.00,0.00,0.00,0.00,0.00,0.00,0.00,NULL,NULL,0.00,NULL,NULL,NULL,NULL,NULL,NULL,NULL),(19,21,7,8000000.00,0.00,8000000.00,0.00,0.00,8000000.00,'UNPAID',0.00,0.00,0.00,'DEMO: lương tháng cố định 8 triệu; ngày công 0 là dữ liệu mẫu, không giảm lương.',8000000.00,8,2026,0.00,0.00,0.00,0.00,0.00,0.00,0.00,0.00,NULL,NULL,0.00,NULL,NULL,NULL,NULL,NULL,NULL,NULL),(42,28,8,10000000.00,0.00,10000000.00,0.00,0.00,8000000.00,'UNPAID',0.00,0.00,0.00,NULL,8000000.00,10,2026,10000000.00,0.00,10000000.00,0.00,0.00,0.00,0.00,2000000.00,'Khấu trừ thuế TNCN không cư trú: 20% trên TNCT 10.000.000 đ = 2.000.000 đ (Điều 18 Thông tư 111/2013/TT-BTC)','PIT_VN_2020',10000000.00,NULL,NULL,NULL,NULL,NULL,NULL,NULL),(43,28,2,6000000.00,0.00,6000000.00,0.00,0.00,4800000.00,'UNPAID',4800000.00,0.00,0.00,NULL,0.00,10,2026,6000000.00,0.00,6000000.00,0.00,0.00,0.00,0.00,1200000.00,'Khấu trừ thuế TNCN không cư trú: 20% trên TNCT 6.000.000 đ = 1.200.000 đ (Điều 18 Thông tư 111/2013/TT-BTC)','PIT_VN_2020',6000000.00,NULL,NULL,NULL,NULL,NULL,NULL,NULL),(44,28,4,5000000.00,0.00,5000000.00,0.00,0.00,4000000.00,'UNPAID',0.00,0.00,0.00,NULL,4000000.00,10,2026,5000000.00,0.00,5000000.00,0.00,0.00,0.00,0.00,1000000.00,'Khấu trừ thuế TNCN không cư trú: 20% trên TNCT 5.000.000 đ = 1.000.000 đ (Điều 18 Thông tư 111/2013/TT-BTC)','PIT_VN_2020',5000000.00,NULL,NULL,NULL,NULL,NULL,NULL,NULL),(45,28,7,9000000.00,0.00,9000000.00,0.00,0.00,7200000.00,'UNPAID',0.00,0.00,0.00,NULL,7200000.00,10,2026,9000000.00,0.00,9000000.00,0.00,0.00,0.00,0.00,1800000.00,'Khấu trừ thuế TNCN không cư trú: 20% trên TNCT 9.000.000 đ = 1.800.000 đ (Điều 18 Thông tư 111/2013/TT-BTC)','PIT_VN_2020',9000000.00,NULL,NULL,NULL,NULL,NULL,NULL,NULL),(46,28,6,8000000.00,0.00,8000000.00,0.00,0.00,6400000.00,'UNPAID',0.00,0.00,0.00,NULL,6400000.00,10,2026,8000000.00,0.00,8000000.00,0.00,0.00,0.00,0.00,1600000.00,'Khấu trừ thuế TNCN không cư trú: 20% trên TNCT 8.000.000 đ = 1.600.000 đ (Điều 18 Thông tư 111/2013/TT-BTC)','PIT_VN_2020',8000000.00,NULL,NULL,NULL,NULL,NULL,NULL,NULL),(47,29,9,25000000.00,22.00,25000000.00,375000.00,3000000.00,26485000.00,'UNPAID',0.00,0.00,1890000.00,NULL,26485000.00,11,2026,0.00,0.00,28375000.00,1890000.00,3870000.00,0.00,11000000.00,0.00,NULL,NULL,0.00,NULL,NULL,NULL,NULL,NULL,NULL,NULL),(48,30,9,25000000.00,0.00,25000000.00,0.00,3000000.00,24593500.00,'UNPAID',0.00,0.00,0.00,NULL,24593500.00,9,2026,15110000.00,0.00,28000000.00,1890000.00,3870000.00,0.00,11000000.00,1516500.00,'Biểu thuế lũy tiến từng phần (TNTT: 15.110.000 đ):\n• Bậc 1 (<= 5M - 5%): 5.000.000 đ x 5% = 250.000 đ\n• Bậc 2 (5M-10M - 10%): 5.000.000 đ x 10% = 500.000 đ\n• Bậc 3 (10M-18M - 15%): 5.110.000 đ x 15% = 766.500 đ\n=> Tổng thuế TNCN khấu trừ = 1.516.500 đ (Điều 22 Luật Thuế TNCN & TT 111/2013/TT-BTC)','PIT_VN_2020',28000000.00,NULL,NULL,NULL,NULL,NULL,NULL,NULL),(49,30,4,5000000.00,0.00,5000000.00,0.00,0.00,4000000.00,'UNPAID',400000.00,0.00,0.00,NULL,3600000.00,9,2026,5000000.00,0.00,5000000.00,0.00,0.00,0.00,0.00,1000000.00,'Khấu trừ thuế TNCN không cư trú: 20% trên TNCT 5.000.000 đ = 1.000.000 đ (Điều 18 Thông tư 111/2013/TT-BTC)','PIT_VN_2020',5000000.00,NULL,NULL,NULL,NULL,NULL,NULL,NULL),(50,30,7,9000000.00,0.00,9000000.00,0.00,0.00,7200000.00,'UNPAID',1000000.00,0.00,0.00,NULL,6200000.00,9,2026,9000000.00,0.00,9000000.00,0.00,0.00,0.00,0.00,1800000.00,'Khấu trừ thuế TNCN không cư trú: 20% trên TNCT 9.000.000 đ = 1.800.000 đ (Điều 18 Thông tư 111/2013/TT-BTC)','PIT_VN_2020',9000000.00,NULL,NULL,NULL,NULL,NULL,NULL,NULL),(51,30,11,10000000.00,0.00,10000000.00,0.00,1500000.00,10555000.00,'UNPAID',0.00,0.00,0.00,NULL,10555000.00,9,2026,0.00,0.00,11500000.00,945000.00,1935000.00,0.00,11000000.00,0.00,'Thu nhập tính thuế <= 0 đ. Thuế TNCN = 0 đ.','PIT_VN_2020',11500000.00,NULL,NULL,NULL,NULL,NULL,NULL,NULL),(52,30,12,14000000.00,0.00,14000000.00,0.00,2000000.00,14553000.00,'UNPAID',0.00,0.00,0.00,NULL,14553000.00,9,2026,3740000.00,0.00,16000000.00,1260000.00,2580000.00,0.00,11000000.00,187000.00,'Biểu thuế lũy tiến từng phần (TNTT: 3.740.000 đ):\n• Bậc 1 (<= 5M - 5%): 3.740.000 đ x 5% = 187.000 đ\n=> Tổng thuế TNCN khấu trừ = 187.000 đ (Điều 22 Luật Thuế TNCN & TT 111/2013/TT-BTC)','PIT_VN_2020',16000000.00,NULL,NULL,NULL,NULL,NULL,NULL,NULL),(62,32,2,6000000.00,0.00,6000000.00,0.00,0.00,6000000.00,'UNPAID',2400000.00,0.00,0.00,NULL,3600000.00,12,2026,0.00,0.00,6000000.00,0.00,0.00,0.00,0.00,0.00,NULL,NULL,0.00,0.00,'Không thuộc diện tham gia BHXH bắt buộc.',0.00,0.00,'EXEMPT',NULL,NULL),(63,32,4,5000000.00,0.00,5000000.00,0.00,0.00,5000000.00,'UNPAID',0.00,0.00,0.00,NULL,5000000.00,12,2026,0.00,0.00,5000000.00,0.00,0.00,0.00,0.00,0.00,NULL,NULL,0.00,0.00,'Không thuộc diện tham gia BHXH bắt buộc.',0.00,0.00,'EXEMPT',NULL,NULL),(64,32,6,8000000.00,0.00,8000000.00,0.00,0.00,8000000.00,'UNPAID',0.00,0.00,0.00,NULL,8000000.00,12,2026,0.00,0.00,8000000.00,0.00,0.00,0.00,0.00,0.00,NULL,NULL,0.00,0.00,'Không thuộc diện tham gia BHXH bắt buộc.',0.00,0.00,'EXEMPT',NULL,NULL),(65,32,7,9000000.00,0.00,9000000.00,0.00,0.00,9000000.00,'UNPAID',0.00,0.00,0.00,NULL,9000000.00,12,2026,0.00,0.00,9000000.00,0.00,0.00,0.00,0.00,0.00,NULL,NULL,0.00,0.00,'Không thuộc diện tham gia BHXH bắt buộc.',0.00,0.00,'EXEMPT',NULL,NULL),(66,32,8,10000000.00,0.00,10000000.00,0.00,0.00,10000000.00,'UNPAID',0.00,0.00,0.00,NULL,10000000.00,12,2026,0.00,0.00,10000000.00,0.00,0.00,0.00,0.00,0.00,NULL,NULL,0.00,0.00,'Không thuộc diện tham gia BHXH bắt buộc.',0.00,0.00,'EXEMPT',NULL,NULL),(67,32,9,25000000.00,0.00,25000000.00,0.00,3000000.00,28000000.00,'UNPAID',0.00,0.00,0.00,NULL,28000000.00,12,2026,0.00,0.00,28000000.00,0.00,0.00,0.00,0.00,0.00,NULL,NULL,0.00,0.00,'Không thuộc diện tham gia BHXH bắt buộc.',0.00,0.00,'EXEMPT',NULL,NULL),(68,32,11,10000000.00,0.00,10000000.00,0.00,1500000.00,11500000.00,'UNPAID',0.00,0.00,0.00,NULL,11500000.00,12,2026,0.00,0.00,11500000.00,0.00,0.00,0.00,0.00,0.00,NULL,NULL,0.00,0.00,'Không thuộc diện tham gia BHXH bắt buộc.',0.00,0.00,'EXEMPT',NULL,NULL),(69,32,12,14000000.00,0.00,14000000.00,0.00,2000000.00,16000000.00,'UNPAID',0.00,0.00,0.00,NULL,16000000.00,12,2026,0.00,0.00,16000000.00,0.00,0.00,0.00,0.00,0.00,NULL,NULL,0.00,0.00,'Không thuộc diện tham gia BHXH bắt buộc.',0.00,0.00,'EXEMPT',NULL,NULL),(70,32,16,2000000.00,0.00,2000000.00,0.00,0.00,2000000.00,'UNPAID',0.00,0.00,0.00,NULL,2000000.00,12,2026,0.00,0.00,2000000.00,0.00,0.00,0.00,0.00,0.00,NULL,NULL,0.00,0.00,'CHƯA ĐỦ CĂN CỨ BHXH: Chưa xác minh diện tham gia bảo hiểm trên hồ sơ nhân sự.',0.00,0.00,'UNVERIFIED',NULL,NULL);
/*!40000 ALTER TABLE `payroll_items` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `payroll_periods`
--

DROP TABLE IF EXISTS `payroll_periods`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payroll_periods` (
  `period_id` bigint NOT NULL AUTO_INCREMENT,
  `period_name` varchar(100) NOT NULL COMMENT 'Bảng lương Tháng 10/2026',
  `branch_id` bigint NOT NULL,
  `month` int NOT NULL,
  `year` int NOT NULL,
  `total_salary` decimal(15,2) NOT NULL DEFAULT '0.00',
  `status` enum('APPROVED','DRAFT','PAID','SUBMITTED') NOT NULL,
  `approved_at` datetime(6) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `paid_at` datetime(6) DEFAULT NULL,
  `payment_method` enum('BANK_TRANSFER','CASH') DEFAULT NULL,
  `payment_reference` varchar(100) DEFAULT NULL,
  `rejection_reason` varchar(500) DEFAULT NULL,
  `submitted_at` datetime(6) DEFAULT NULL,
  `total_advance_allocated` decimal(15,2) DEFAULT NULL,
  `total_allowance` decimal(15,2) DEFAULT NULL,
  `total_base_salary` decimal(15,2) DEFAULT NULL,
  `total_bonus` decimal(15,2) DEFAULT NULL,
  `total_commission` decimal(15,2) DEFAULT NULL,
  `total_deduction` decimal(15,2) DEFAULT NULL,
  `total_remaining_payable` decimal(15,2) DEFAULT NULL,
  `updated_at` datetime(6) NOT NULL,
  `approved_by` bigint DEFAULT NULL,
  `paid_by` bigint DEFAULT NULL,
  `submitted_by` bigint DEFAULT NULL,
  `tax_policy_code` varchar(50) DEFAULT NULL,
  `total_gross_salary` decimal(15,2) DEFAULT NULL,
  `total_insurance_employee` decimal(15,2) DEFAULT NULL,
  `total_insurance_employer` decimal(15,2) DEFAULT NULL,
  `total_pit_amount` decimal(15,2) DEFAULT NULL,
  PRIMARY KEY (`period_id`),
  UNIQUE KEY `uk_payroll_period` (`branch_id`,`month`,`year`),
  KEY `FKq8qnn7lisvofqg8i11fd8tfll` (`approved_by`),
  KEY `FKn7huwiukib6lvp4olo3tkyway` (`paid_by`),
  KEY `FKk7c39hutswfbn8hkobyjlwnfw` (`submitted_by`),
  CONSTRAINT `fk_pp_branch_payroll` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `FKk7c39hutswfbn8hkobyjlwnfw` FOREIGN KEY (`submitted_by`) REFERENCES `staff_profiles` (`staff_id`),
  CONSTRAINT `FKn7huwiukib6lvp4olo3tkyway` FOREIGN KEY (`paid_by`) REFERENCES `staff_profiles` (`staff_id`),
  CONSTRAINT `FKq8qnn7lisvofqg8i11fd8tfll` FOREIGN KEY (`approved_by`) REFERENCES `staff_profiles` (`staff_id`)
) ENGINE=InnoDB AUTO_INCREMENT=33 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `payroll_periods`
--

LOCK TABLES `payroll_periods` WRITE;
/*!40000 ALTER TABLE `payroll_periods` DISABLE KEYS */;
INSERT INTO `payroll_periods` VALUES (19,'DEMO FT32 PAST | Lương tháng 6/2026',1,6,2026,8000000.00,'PAID','2026-06-27 09:00:00.000000','2026-06-25 08:00:00.000000','2026-06-28 10:00:00.000000','BANK_TRANSFER','D26B1-LUONG-6',NULL,'2026-06-26 08:00:00.000000',1000000.00,0.00,8000000.00,0.00,0.00,0.00,7000000.00,'2026-06-28 10:00:00.000000',1,1,1,NULL,NULL,NULL,NULL,NULL),(20,'DEMO FT32 PAST | Lương tháng 7/2026',1,7,2026,8000000.00,'APPROVED','2026-07-27 09:00:00.000000','2026-07-25 08:00:00.000000',NULL,NULL,NULL,NULL,'2026-07-26 08:00:00.000000',0.00,0.00,8000000.00,0.00,0.00,0.00,8000000.00,'2026-07-27 10:00:00.000000',1,NULL,1,NULL,NULL,NULL,NULL,NULL),(21,'DEMO FT32 PAST | Lương tháng 8/2026',1,8,2026,8000000.00,'SUBMITTED',NULL,'2026-08-25 08:00:00.000000',NULL,NULL,NULL,NULL,'2026-08-26 08:00:00.000000',0.00,0.00,8000000.00,0.00,0.00,0.00,8000000.00,'2026-08-26 10:00:00.000000',NULL,NULL,1,NULL,NULL,NULL,NULL,NULL),(28,'Bảng lương tháng 10/2026 - Cơ sở Quận 1',1,10,2026,30400000.00,'DRAFT',NULL,'2026-11-08 23:26:12.357767',NULL,NULL,NULL,NULL,NULL,4800000.00,0.00,38000000.00,0.00,0.00,0.00,25600000.00,'2026-11-08 23:26:12.413591',NULL,NULL,NULL,'PIT_VN_2020',38000000.00,0.00,0.00,7600000.00),(29,'Bảng lương T11/2026 - CN01',1,11,2026,25000000.00,'DRAFT',NULL,'2026-11-12 19:34:05.000000',NULL,NULL,NULL,NULL,NULL,0.00,3000000.00,25000000.00,0.00,375000.00,0.00,28375000.00,'2026-11-12 19:34:05.000000',NULL,NULL,NULL,NULL,28375000.00,1890000.00,3870000.00,0.00),(30,'Bảng lương tháng 9/2026 - Cơ sở Quận 1',1,9,2026,60901500.00,'DRAFT',NULL,'2026-11-12 19:53:40.858340',NULL,NULL,NULL,NULL,NULL,1400000.00,6500000.00,63000000.00,0.00,0.00,0.00,59501500.00,'2026-11-12 19:53:40.900087',NULL,NULL,NULL,'PIT_VN_2020',69500000.00,4095000.00,8385000.00,4503500.00),(32,'Bảng lương tháng 12/2026 - Cơ sở Quận 1',1,12,2026,95500000.00,'DRAFT',NULL,'2026-11-20 13:40:05.528422',NULL,NULL,NULL,NULL,NULL,2400000.00,6500000.00,89000000.00,0.00,0.00,0.00,93100000.00,'2026-11-20 13:40:05.569431',NULL,NULL,NULL,NULL,95500000.00,0.00,0.00,0.00);
/*!40000 ALTER TABLE `payroll_periods` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `performed_services`
--

DROP TABLE IF EXISTS `performed_services`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `performed_services` (
  `performed_id` bigint NOT NULL AUTO_INCREMENT,
  `visit_id` bigint NOT NULL,
  `plan_item_id` bigint DEFAULT NULL COMMENT 'Liên kết hạng mục trong kế hoạch điều trị (FT15-FT16)',
  `profile_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `service_id` bigint NOT NULL,
  `tooth_numbers` varchar(50) DEFAULT NULL COMMENT 'Vị trí răng thực tế (FDI: 11, 21, 36...)',
  `quantity` decimal(5,2) NOT NULL DEFAULT '1.00',
  `unit_price` decimal(15,2) NOT NULL DEFAULT '0.00',
  `discount_amount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `final_price` decimal(15,2) NOT NULL DEFAULT '0.00',
  `doctor_id` bigint NOT NULL,
  `assistant_id` bigint DEFAULT NULL,
  `completed_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `status` enum('CANCELLED','COMPLETED') NOT NULL,
  `clinical_notes` text,
  `step_name` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`performed_id`),
  KEY `idx_ps_visit` (`visit_id`),
  KEY `idx_ps_doctor` (`doctor_id`,`completed_at`),
  KEY `fk_ps_plan_item` (`plan_item_id`),
  KEY `fk_ps_profile` (`profile_id`),
  KEY `fk_ps_branch` (`branch_id`),
  KEY `fk_ps_svc` (`service_id`),
  KEY `fk_ps_assistant` (`assistant_id`),
  CONSTRAINT `fk_ps_assistant` FOREIGN KEY (`assistant_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_ps_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_ps_doctor` FOREIGN KEY (`doctor_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_ps_plan_item` FOREIGN KEY (`plan_item_id`) REFERENCES `treatment_plan_items` (`plan_item_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_ps_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_ps_svc` FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_ps_visit` FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=122 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Dịch vụ nha khoa thực tế hoàn thành';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `performed_services`
--

LOCK TABLES `performed_services` WRITE;
/*!40000 ALTER TABLE `performed_services` DISABLE KEYS */;
INSERT INTO `performed_services` VALUES (1,1,NULL,1,1,5,NULL,1.00,10000.00,0.00,10000.00,1,NULL,'2026-10-22 10:43:27','COMPLETED',NULL,NULL),(8,7,NULL,1,1,6,NULL,1.00,500000.00,0.00,500000.00,1,NULL,'2026-10-24 20:41:35','COMPLETED','VIS-FT21-DEMO-02_SERVICE_1',NULL),(9,7,NULL,1,1,6,NULL,1.00,500000.00,0.00,500000.00,1,NULL,'2026-10-24 20:41:35','COMPLETED','VIS-FT21-DEMO-02_SERVICE_2',NULL),(11,1,NULL,1,1,12,NULL,1.00,150000.00,0.00,150000.00,1,NULL,'2026-10-24 14:26:34','COMPLETED',NULL,NULL),(12,1,NULL,1,1,11,NULL,1.00,200000.00,0.00,200000.00,1,NULL,'2026-10-24 14:26:41','COMPLETED',NULL,NULL),(13,9,NULL,2,1,11,NULL,1.00,200000.00,0.00,200000.00,1,NULL,'2026-10-26 15:44:21','COMPLETED',NULL,NULL),(14,9,NULL,2,1,6,NULL,1.00,10000.00,0.00,10000.00,1,NULL,'2026-10-26 15:44:21','COMPLETED',NULL,NULL),(15,9,NULL,2,1,7,NULL,1.00,50000.00,0.00,50000.00,1,NULL,'2026-10-26 17:08:58','COMPLETED',NULL,NULL),(16,7,NULL,1,1,6,NULL,1.00,500000.00,0.00,500000.00,1,NULL,'2026-10-26 18:56:34','COMPLETED',NULL,NULL),(17,9,NULL,2,1,11,NULL,1.00,200000.00,0.00,200000.00,1,NULL,'2026-10-26 18:56:34','COMPLETED',NULL,NULL),(18,13,NULL,2,1,6,NULL,1.00,500000.00,0.00,500000.00,1,NULL,'2026-10-28 22:41:06','COMPLETED','DEMO_V8_SERVICE_FD550812',NULL),(19,9,NULL,2,1,6,NULL,1.00,500000.00,0.00,500000.00,1,NULL,'2026-10-28 23:07:32','COMPLETED',NULL,NULL),(20,9,NULL,2,1,11,NULL,1.00,200000.00,0.00,200000.00,1,NULL,'2026-10-28 23:07:58','COMPLETED',NULL,NULL),(21,9,NULL,2,1,12,NULL,1.00,200000.00,0.00,200000.00,1,NULL,'2026-10-29 09:10:34','COMPLETED',NULL,NULL),(22,9,NULL,2,1,6,NULL,1.00,500000.00,0.00,500000.00,1,NULL,'2026-10-29 09:10:34','COMPLETED',NULL,NULL),(23,15,6,15,1,5,'Toàn hàm',16.00,10000.00,0.00,160000.00,1,NULL,'2026-11-03 17:59:10','COMPLETED','Từ KHDT: [CĐ #1] Tái khám kiểm tra lành thương & Cắt chỉ',NULL),(24,15,5,15,1,5,'Toàn hàm',16.00,10000.00,0.00,160000.00,1,NULL,'2026-11-03 17:59:21','CANCELLED','Từ KHDT: [CĐ #1] Chụp phim & Phẫu thuật nhổ răng khôn máy Piezotome',NULL),(25,16,7,15,1,12,'Toàn hàm, 16, 17, 15, 22, 21, 18',17.00,150000.00,0.00,2550000.00,8,NULL,'2026-11-06 18:47:40','CANCELLED','Từ KHDT: [CĐ #1] Cạo vôi răng siêu âm & Đánh bóng toàn hàm',NULL),(26,16,8,15,1,12,'22, 23, 24',17.00,150000.00,0.00,2550000.00,8,NULL,'2026-11-06 18:50:08','CANCELLED','Từ KHDT: [CĐ #1] Giai đoạn 2',NULL),(27,16,5,15,1,5,'Toàn hàm',16.00,10000.00,0.00,160000.00,8,NULL,'2026-11-06 18:52:37','CANCELLED','Từ KHDT: [CĐ #1] Chụp phim & Phẫu thuật nhổ răng khôn máy Piezotome',NULL),(28,16,9,15,1,12,'26, 27, 28',17.00,150000.00,0.00,2550000.00,8,NULL,'2026-11-06 18:54:30','CANCELLED','Từ KHDT: [CĐ #1] Giai đoạn 3',NULL),(29,16,11,15,1,9,'Toàn hàm, 11, 12, 13, 14, 15, 16, 17, 18',1.00,500000.00,0.00,500000.00,8,NULL,'2026-11-06 18:58:58','COMPLETED','Từ KHDT: [CĐ #1] Mở tủy, tạo hình ống tủy & Đặt thuốc sát khuẩn',NULL),(30,16,10,15,1,12,'11, 12, 13, 14',17.00,150000.00,0.00,2550000.00,8,NULL,'2026-11-06 19:08:42','CANCELLED','Từ KHDT: [CĐ #1] Giai đoạn 4',NULL),(31,16,8,15,1,12,'22, 23, 24',17.00,150000.00,0.00,2550000.00,8,NULL,'2026-11-06 19:08:43','CANCELLED','Từ KHDT: [CĐ #1] Giai đoạn 2',NULL),(32,16,7,15,1,12,'Toàn hàm, 16, 17, 15, 22, 21, 18',17.00,150000.00,0.00,2550000.00,8,NULL,'2026-11-06 19:08:43','CANCELLED','Từ KHDT: [CĐ #1] Cạo vôi răng siêu âm & Đánh bóng toàn hàm',NULL),(33,17,16,2,1,9,'Toàn hàm',1.00,500000.00,0.00,500000.00,8,NULL,'2026-11-06 20:03:47','COMPLETED','Từ KHDT: [CĐ #1] Chụp phim & Phẫu thuật nhổ răng khôn máy Piezotome',NULL),(34,17,17,2,1,9,'Toàn hàm',1.00,500000.00,0.00,500000.00,8,NULL,'2026-11-06 20:06:57','COMPLETED','Từ KHDT: [CĐ #1] Tái khám kiểm tra lành thương & Cắt chỉ',NULL),(35,17,18,2,1,9,'18',1.00,500000.00,0.00,500000.00,8,NULL,'2026-11-06 20:06:58','COMPLETED','Từ KHDT: [CĐ #1] Giai đoạn 3',NULL),(36,17,NULL,2,1,11,'Toàn hàm',1.00,200000.00,0.00,200000.00,8,NULL,'2026-11-06 19:57:33','COMPLETED','Chỉ định cận lâm sàng [CĐ9134]: Chụp Cephalometric sọ nghiêng - Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL),(37,17,NULL,2,1,7,'Toàn hàm',1.00,50000.00,0.00,50000.00,8,NULL,'2026-11-06 19:57:35','COMPLETED','Chỉ định cận lâm sàng [CĐ9134]: Chụp X-quang quanh chóp (Periapical) - Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL),(38,16,NULL,15,1,11,'Toàn hàm',1.00,200000.00,0.00,200000.00,8,NULL,'2026-11-06 18:45:12','COMPLETED','Chỉ định cận lâm sàng [CĐ9098]: Chụp Cephalometric sọ nghiêng - Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL),(39,16,NULL,15,1,10,'máu',1.00,200000.00,0.00,200000.00,8,NULL,'2026-11-06 18:45:08','COMPLETED','Chỉ định cận lâm sàng [CĐ9098]: Xét nghiệm máu đông (PT/APTT/INR) - Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL),(40,16,NULL,15,1,7,'hàm trên',1.00,50000.00,0.00,50000.00,8,NULL,'2026-11-06 18:45:09','COMPLETED','Chỉ định cận lâm sàng [CĐ9098]: Chụp X-quang quanh chóp (Periapical) - Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL),(44,18,7,15,1,12,'Toàn hàm, 16, 17, 15, 22, 21, 18',17.00,150000.00,0.00,2550000.00,8,NULL,'2026-11-08 16:14:45','COMPLETED','Từ KHDT: [CĐ #1] Cạo vôi răng siêu âm & Đánh bóng toàn hàm',NULL),(46,18,12,15,1,9,'Toàn hàm, 18, 14, 15, 16',5.00,500000.00,0.00,2500000.00,8,NULL,'2026-11-08 16:31:08','COMPLETED','Từ KHDT: [CĐ #1] Hàn kín ống tủy vĩnh viễn & Trám phục hồi',NULL),(47,18,13,15,1,5,'Toàn hàm',1.00,10000.00,0.00,10000.00,8,NULL,'2026-11-08 16:31:56','COMPLETED','Từ KHDT: [CĐ #1] Mở tủy, tạo hình ống tủy & Đặt thuốc sát khuẩn',NULL),(48,18,14,15,1,5,'Toàn hàm',1.00,10000.00,0.00,10000.00,8,NULL,'2026-11-08 16:31:57','COMPLETED','Từ KHDT: [CĐ #1] Hàn kín ống tủy vĩnh viễn & Trám phục hồi',NULL),(50,19,NULL,1,1,11,'r4',1.00,200000.00,0.00,200000.00,8,NULL,'2026-11-08 22:13:52','COMPLETED','Chỉ định cận lâm sàng [CĐ4358]: Chụp Cephalometric sọ nghiêng - Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL),(51,19,21,1,1,5,'Toàn hàm',1.00,5000.00,0.00,5000.00,8,NULL,'2026-11-08 22:19:12','COMPLETED','Từ KHDT: Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)','Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding'),(52,19,22,1,1,5,'Toàn hàm',1.00,5000.00,0.00,5000.00,8,NULL,'2026-11-08 22:19:13','COMPLETED','Từ KHDT: Đắp Composite thẩm mỹ & Đánh bóng hoàn tất ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)','Đắp Composite thẩm mỹ & Đánh bóng hoàn tất'),(53,21,NULL,14,1,7,'Toàn hàm',1.00,50000.00,0.00,50000.00,8,NULL,'2026-11-08 22:34:08','COMPLETED','Chỉ định cận lâm sàng [CĐ3308]: Chụp X-quang quanh chóp (Periapical) - Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL),(54,21,26,14,1,10,'Toàn hàm, 41',2.00,100000.00,0.00,200000.00,8,NULL,'2026-11-08 22:38:12','CANCELLED','Từ KHDT: Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)','Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding'),(55,21,27,14,1,10,'Toàn hàm, 41',1.00,100000.00,0.00,100000.00,8,NULL,'2026-11-08 22:38:12','CANCELLED','Từ KHDT: nhổ răng số 1 ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)','nhổ răng số 1'),(56,21,26,14,1,10,'Toàn hàm, 41',2.00,100000.00,0.00,200000.00,8,NULL,'2026-11-08 22:38:19','COMPLETED','Từ KHDT: Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)','Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding'),(57,21,27,14,1,10,'Toàn hàm, 41',1.00,100000.00,0.00,100000.00,8,NULL,'2026-11-08 22:38:19','COMPLETED','Từ KHDT: nhổ răng số 1 ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)','nhổ răng số 1'),(58,22,28,14,1,10,'43, 44',2.00,100000.00,0.00,200000.00,8,NULL,'2026-11-09 16:25:47','CANCELLED','Từ KHDT: nhổ răng số 2 ([CĐ #1] Giai đoạn 2)','nhổ răng số 2'),(59,22,29,14,1,10,'45, 46',2.00,110000.00,0.00,220000.00,8,NULL,'2026-11-09 16:25:48','CANCELLED','Từ KHDT: nhổ răng số 3 ([CĐ #1] Giai đoạn 3)','nhổ răng số 3'),(60,18,NULL,15,1,10,'Toàn hàm',1.00,200000.00,0.00,200000.00,8,NULL,'2026-11-09 22:24:02','COMPLETED','Chỉ định cận lâm sàng [CĐ1883]: Xét nghiệm máu đông (PT/APTT/INR) - Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL),(61,18,NULL,15,1,7,'Toàn hàm',1.00,50000.00,0.00,50000.00,8,NULL,'2026-11-09 22:24:04','COMPLETED','Chỉ định cận lâm sàng [CĐ1883]: Chụp X-quang quanh chóp (Periapical) - Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL),(62,18,36,15,1,7,'17, 18',2.00,30000.00,0.00,60000.00,8,NULL,'2026-11-09 22:25:08','COMPLETED','Từ KHDT: Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)','Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding'),(63,18,37,15,1,7,'17, 18',2.00,40000.00,0.00,80000.00,8,NULL,'2026-11-09 22:25:09','COMPLETED','Từ KHDT: Đắp Composite thẩm mỹ & Đánh bóng hoàn tất ([CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite)','Đắp Composite thẩm mỹ & Đánh bóng hoàn tất'),(64,18,38,15,1,7,'17, 18',2.00,125000.00,0.00,250000.00,8,NULL,'2026-11-09 22:25:09','COMPLETED','Từ KHDT: Xử lý bề mặt men ngà (Etching & Bonding) ([CĐ #1] Giai đoạn 2)','Xử lý bề mặt men ngà (Etching & Bonding)'),(65,22,30,14,1,10,'47, 48',2.00,120000.00,0.00,240000.00,8,NULL,'2026-11-09 22:45:03','CANCELLED','Từ KHDT: nhổ răng số 4 ([CĐ #1] Giai đoạn 4)','nhổ răng số 4'),(66,22,31,14,1,10,'47',1.00,110000.00,0.00,110000.00,8,NULL,'2026-11-09 22:45:04','CANCELLED','Từ KHDT: nhổ răng số 5 ([CĐ #1] Giai đoạn 5)','nhổ răng số 5'),(67,22,31,14,1,10,'47',1.00,110000.00,0.00,110000.00,8,NULL,'2026-11-09 22:49:11','CANCELLED','Từ KHDT: nhổ răng số 5 ([CĐ #1] Giai đoạn 5)','nhổ răng số 5'),(68,22,28,14,1,10,'43, 44',2.00,100000.00,0.00,200000.00,8,NULL,'2026-11-09 22:52:16','COMPLETED','Từ KHDT: nhổ răng số 2 ([CĐ #1] Giai đoạn 2)','nhổ răng số 2'),(69,22,29,14,1,10,'45, 46',2.00,110000.00,0.00,220000.00,8,NULL,'2026-11-09 22:53:08','COMPLETED','Từ KHDT: nhổ răng số 3 ([CĐ #1] Giai đoạn 3)','nhổ răng số 3'),(70,23,40,16,1,19,'48',1.00,2500000.00,0.00,2500000.00,9,NULL,'2026-11-12 19:34:05','COMPLETED','Thực hiện thành công, không biến chứng','Tiểu phẫu nhổ răng khôn R48'),(71,20,NULL,2,1,10,'Toàn hàm',1.00,200000.00,0.00,200000.00,8,NULL,'2026-11-13 20:08:35','COMPLETED','Chỉ định cận lâm sàng [CĐ8978]: Xét nghiệm máu đông (PT/APTT/INR) - Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL),(72,34,NULL,19,1,7,'Toàn hàm',1.00,50000.00,0.00,50000.00,8,NULL,'2026-11-14 11:51:38','COMPLETED','Chỉ định cận lâm sàng [CĐ2291]: Chụp X-quang quanh chóp (Periapical) - Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL),(73,34,NULL,19,1,29,'Toàn hàm',1.00,5000000.00,0.00,5000000.00,8,NULL,'2026-11-14 16:25:42','CANCELLED','Từ KHDT: Mài sửa soạn cùi răng & Lấy dấu chính xác ([CĐ #1] Mài cùi răng, lấy dấu & Gắn răng tạm)','Mài sửa soạn cùi răng & Lấy dấu chính xác'),(74,34,NULL,19,1,29,'Toàn hàm',1.00,5000000.00,0.00,5000000.00,8,NULL,'2026-11-14 16:25:43','CANCELLED','Từ KHDT: Gắn răng tạm bảo vệ tủy ([CĐ #1] Mài cùi răng, lấy dấu & Gắn răng tạm)','Gắn răng tạm bảo vệ tủy'),(75,34,NULL,19,1,29,'Toàn hàm',1.00,5000000.00,0.00,5000000.00,8,NULL,'2026-11-14 16:37:32','CANCELLED','Từ KHDT: Mài sửa soạn cùi răng & Lấy dấu chính xác ([CĐ #1] Mài cùi răng, lấy dấu & Gắn răng tạm)','Mài sửa soạn cùi răng & Lấy dấu chính xác'),(76,34,NULL,19,1,29,'Toàn hàm',1.00,5000000.00,0.00,5000000.00,8,NULL,'2026-11-14 16:37:32','CANCELLED','Từ KHDT: Gắn răng tạm bảo vệ tủy ([CĐ #1] Mài cùi răng, lấy dấu & Gắn răng tạm)','Gắn răng tạm bảo vệ tủy'),(77,36,30,14,1,10,'47, 48',2.00,120000.00,0.00,240000.00,8,NULL,'2026-11-14 17:29:43','COMPLETED','Từ KHDT: nhổ răng số 4 ([CĐ #1] Giai đoạn 4)','nhổ răng số 4'),(78,36,31,14,1,10,'47',1.00,110000.00,0.00,110000.00,8,NULL,'2026-11-14 17:29:43','COMPLETED','Từ KHDT: nhổ răng số 5 ([CĐ #1] Giai đoạn 5)','nhổ răng số 5'),(79,36,32,14,1,10,'48',1.00,180000.00,0.00,180000.00,8,NULL,'2026-11-14 17:29:44','COMPLETED','Từ KHDT: nhổ răng số 6 ([CĐ #1] Giai đoạn 6)','nhổ răng số 6'),(80,34,51,19,1,29,'Toàn hàm',1.00,0.00,0.00,0.00,8,NULL,'2026-11-14 19:45:48','CANCELLED','Đã bao gồm trong KHĐT: vệ sinh răng miệng ([SV #1] Sửa soạn xoang sâu & Trám phục hồi Composite)','vệ sinh răng miệng'),(81,34,52,19,1,29,'Toàn hàm',1.00,0.00,0.00,0.00,8,NULL,'2026-11-14 19:45:49','CANCELLED','Đã bao gồm trong KHĐT: tư vấn ([SV #1] Sửa soạn xoang sâu & Trám phục hồi Composite)','tư vấn'),(82,34,51,19,1,29,'Toàn hàm',1.00,0.00,0.00,0.00,8,NULL,'2026-11-15 14:23:12','COMPLETED','Đã bao gồm trong KHĐT: vệ sinh răng miệng ([SV #1] Sửa soạn xoang sâu & Trám phục hồi Composite)','vệ sinh răng miệng'),(83,34,52,19,1,29,'Toàn hàm',1.00,0.00,0.00,0.00,8,NULL,'2026-11-15 14:23:12','COMPLETED','Đã bao gồm trong KHĐT: tư vấn ([SV #1] Sửa soạn xoang sâu & Trám phục hồi Composite)','tư vấn'),(84,34,62,19,1,29,'Toàn hàm',1.00,0.00,0.00,0.00,8,NULL,'2026-11-18 21:28:38','COMPLETED','Đã bao gồm trong KHĐT: niềng 1 ([SV #1] Giai đoạn 2)','niềng 1'),(85,34,63,19,1,29,'Toàn hàm',1.00,0.00,0.00,0.00,8,NULL,'2026-11-18 21:28:40','COMPLETED','Đã bao gồm trong KHĐT: Thủ thuật bổ sung ([SV #1] Giai đoạn 2)','Thủ thuật bổ sung'),(86,49,NULL,20,1,5,'25',1.00,10000.00,0.00,10000.00,16,NULL,'2026-11-22 09:29:01','COMPLETED','Chỉ định cận lâm sàng [CĐ5697]: testtest1 - Đã hoàn tất đọc phim cận lâm sàng',NULL),(87,47,NULL,20,1,20,NULL,1.00,4500000.00,0.00,4500000.00,16,NULL,'2026-11-22 09:50:23','COMPLETED','Hoàn tất theo quy trình: Phục hình mão sứ Zirconia','Bọc răng sứ Zirconia cao cấp'),(88,47,75,20,1,20,'Toàn hàm',1.00,500000.00,0.00,500000.00,16,NULL,'2026-11-22 10:07:42','COMPLETED','Hoàn tất theo quy trình từng bước: Phục hình mão sứ Zirconia','Khám lâm sàng cùi răng'),(89,47,NULL,20,1,7,'Toàn, hàm',1.00,50000.00,0.00,50000.00,16,NULL,'2026-11-22 10:08:19','COMPLETED','Chỉ định cận lâm sàng [CĐ5268]: Chụp X-quang quanh chóp (Periapical) - Đã hoàn tất đọc phim cận lâm sàng',NULL),(90,47,76,20,1,20,'Toàn hàm',1.00,500000.00,0.00,500000.00,16,NULL,'2026-11-22 10:08:25','COMPLETED','Hoàn tất theo quy trình từng bước: Phục hình mão sứ Zirconia','X-quang kiểm tra mô quanh chóp'),(91,52,83,23,1,20,'Toàn hàm',1.00,500000.00,0.00,500000.00,17,NULL,'2026-11-22 11:12:11','COMPLETED','Hoàn tất theo quy trình từng bước: Phục hình mão sứ Zirconia','Khám lâm sàng cùi răng'),(92,52,NULL,23,1,7,'Toàn, hàm',1.00,50000.00,0.00,50000.00,17,NULL,'2026-11-22 11:12:25','COMPLETED','Chỉ định cận lâm sàng [CLS-DEMO-48]: Chụp X-quang quanh chóp (Periapical) - Đã hoàn tất đọc phim cận lâm sàng',NULL),(93,52,84,23,1,20,'Toàn hàm',1.00,500000.00,0.00,500000.00,17,NULL,'2026-11-22 11:12:29','COMPLETED','Hoàn tất theo quy trình từng bước: Phục hình mão sứ Zirconia','X-quang kiểm tra mô quanh chóp'),(94,52,NULL,23,1,16,'48',1.00,100000.00,0.00,100000.00,17,NULL,'2026-11-22 07:57:41','COMPLETED','Chỉ định cận lâm sàng [CLS-DEMO-48]: Chụp X-quang quanh chóp kỹ thuật số - Răng 48 mọc lệch ngang 90° sát ống thần kinh răng dưới.',NULL),(95,50,NULL,21,1,16,'16',1.00,100000.00,0.00,100000.00,17,NULL,'2026-11-22 07:42:41','COMPLETED','Chỉ định cận lâm sàng [CLS-DEMO-16]: Chụp X-quang quanh chóp kỹ thuật số - 3 ống tủy răng 16 trám bít đặc, chiều dài chuẩn, vùng quanh chóp sạch không có tiêu xương.',NULL),(96,51,NULL,22,1,16,'36',1.00,100000.00,0.00,100000.00,18,NULL,'2026-11-22 07:52:41','COMPLETED','Chỉ định cận lâm sàng [CLS-DEMO-36]: Chụp X-quang quanh chóp kỹ thuật số - Sâu sát buồng tủy, có vùng thấu quang nhẹ quanh chóp chân gần R36.',NULL),(97,57,93,16,1,20,'Toàn hàm',1.00,500000.00,0.00,500000.00,16,NULL,'2026-11-22 14:03:26','COMPLETED','Hoàn tất theo quy trình từng bước: Phục hình mão sứ Zirconia','Khám lâm sàng cùi răng'),(98,57,NULL,16,1,7,'Toàn, hàm',1.00,50000.00,0.00,50000.00,16,NULL,'2026-11-22 14:04:11','COMPLETED','Chỉ định cận lâm sàng [CĐ1112]: Chụp X-quang quanh chóp (Periapical) - Đã hoàn tất đọc phim cận lâm sàng',NULL),(99,57,94,16,1,20,'Toàn hàm',1.00,500000.00,0.00,500000.00,16,NULL,'2026-11-22 14:04:28','COMPLETED','Hoàn tất theo quy trình từng bước: Phục hình mão sứ Zirconia','X-quang kiểm tra mô quanh chóp'),(100,57,101,16,1,20,'Toàn hàm',1.00,500000.00,0.00,500000.00,16,NULL,'2026-11-22 14:18:49','COMPLETED','Hoàn tất theo quy trình từng bước: Phục hình mão sứ Zirconia','Khám lâm sàng cùi răng'),(101,57,NULL,16,1,7,'Toàn, hàm',1.00,50000.00,0.00,50000.00,16,NULL,'2026-11-22 14:19:22','COMPLETED','Chỉ định cận lâm sàng [CĐ1112]: Chụp X-quang quanh chóp (Periapical) - Đã hoàn tất đọc phim cận lâm sàng',NULL),(102,57,102,16,1,20,'Toàn hàm',1.00,500000.00,0.00,500000.00,16,NULL,'2026-11-22 14:19:27','COMPLETED','Hoàn tất theo quy trình từng bước: Phục hình mão sứ Zirconia','X-quang kiểm tra mô quanh chóp'),(103,58,109,4,1,56,'Toàn hàm',1.00,100000.00,0.00,100000.00,8,NULL,'2026-11-25 22:50:29','CANCELLED','Từ KHDT: Khám lâm sàng và giải thích ([SV #1] 1)','Khám lâm sàng và giải thích'),(104,58,109,4,1,56,'Toàn hàm',1.00,100000.00,0.00,100000.00,8,NULL,'2026-11-25 22:57:15','COMPLETED','Từ KHDT: Khám lâm sàng và giải thích ([SV #1] 1)','Khám lâm sàng và giải thích'),(105,58,110,4,1,56,'Toàn hàm',1.00,100000.00,0.00,100000.00,8,NULL,'2026-11-25 23:00:00','COMPLETED','Hoàn tất theo quy trình từng bước: 1','x-quang'),(106,58,NULL,4,1,7,'Toàn hàm',1.00,50000.00,0.00,50000.00,8,NULL,'2026-11-25 23:00:08','COMPLETED','Chỉ định cận lâm sàng [CĐ5621]: Chụp X-quang quanh chóp (Periapical) - Đã hoàn tất đọc phim cận lâm sàng',NULL),(107,58,111,4,1,56,'Toàn hàm',1.00,100000.00,0.00,100000.00,8,NULL,'2026-11-25 23:00:13','COMPLETED','Hoàn tất theo quy trình từng bước: 1','nhổ răng'),(108,62,NULL,33,499,14,'',1.00,150000.00,0.00,150000.00,24,NULL,'2026-11-28 16:29:26','COMPLETED','Khám tổng quát răng miệng, tư vấn kế hoạch điều trị','Khám & Tư vấn tổng quát'),(109,62,NULL,33,499,15,'',1.00,300000.00,0.00,300000.00,24,NULL,'2026-11-28 16:29:26','COMPLETED','Lấy cao răng siêu âm toàn hàm và đánh bóng','Lấy cao răng & Đánh bóng siêu âm'),(110,62,NULL,33,499,17,'46',1.00,450000.00,0.00,450000.00,24,NULL,'2026-11-28 16:29:26','COMPLETED','Làm sạch xoang sâu và trám Composite 3M răng 46','Trám răng thẩm mỹ Composite 3M'),(111,63,NULL,37,499,14,'',1.00,150000.00,0.00,150000.00,24,NULL,'2026-11-28 16:29:26','COMPLETED','Khám và chỉ định điều trị tủy răng 25','Khám & Tư vấn tổng quát'),(112,63,NULL,37,499,33,'25',1.00,400000.00,0.00,400000.00,24,NULL,'2026-11-28 16:29:26','COMPLETED','Điều trị nội nha răng 01 chân số 25','Điều trị tủy răng 01 chân'),(113,63,NULL,37,499,36,'25',1.00,100000.00,0.00,100000.00,24,NULL,'2026-11-28 16:29:26','COMPLETED','Hàn kín thân răng sau điều trị tủy răng 25','Hàn răng sâu'),(114,64,NULL,34,499,14,'',1.00,150000.00,0.00,150000.00,25,NULL,'2026-11-28 16:30:39','COMPLETED','Khám tổng quát và đánh giá khớp cắn','Khám & Tư vấn tổng quát'),(115,64,NULL,34,499,17,'16',1.00,450000.00,0.00,450000.00,25,NULL,'2026-11-28 16:30:39','COMPLETED','Trám phục hồi mặt nhai răng 16 bằng Composite 3M','Trám răng thẩm mỹ Composite 3M'),(116,65,NULL,35,499,14,'',1.00,150000.00,0.00,150000.00,26,NULL,'2026-11-28 16:30:39','COMPLETED','Khám nha chu tổng quát','Khám & Tư vấn tổng quát'),(117,65,NULL,35,499,15,'',1.00,300000.00,0.00,300000.00,26,NULL,'2026-11-28 16:30:39','COMPLETED','Lấy cao răng siêu âm và bơm rửa túi nướu','Lấy cao răng & Đánh bóng siêu âm'),(118,66,NULL,36,499,14,'',1.00,150000.00,0.00,150000.00,27,NULL,'2026-11-28 16:30:40','COMPLETED','Khám lâm sàng và test tủy răng 36','Khám & Tư vấn tổng quát'),(119,66,NULL,36,499,18,'36',1.00,1800000.00,0.00,1800000.00,27,NULL,'2026-11-28 16:30:40','COMPLETED','Mở tủy, tạo hình làm sạch và trám bít 3 ống tủy răng 36','Điều trị tủy răng hàm (Nội nha)'),(120,66,NULL,36,499,17,'36',1.00,450000.00,0.00,450000.00,27,NULL,'2026-11-28 16:30:40','COMPLETED','Trám tái tạo thân răng 36 bằng Composite 3M','Trám răng thẩm mỹ Composite 3M'),(121,61,NULL,2,1,7,'r16',1.00,50000.00,0.00,50000.00,8,NULL,'2026-11-28 17:45:55','COMPLETED','Chỉ định cận lâm sàng [CĐ3318]: Chụp X-quang quanh chóp (Periapical) - Đã chụp phim/xét nghiệm đạt chuẩn, không có bất thường',NULL);
/*!40000 ALTER TABLE `performed_services` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `permissions`
--

DROP TABLE IF EXISTS `permissions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `permissions` (
  `permission_id` bigint NOT NULL AUTO_INCREMENT,
  `permission_code` varchar(100) NOT NULL,
  `module` varchar(50) NOT NULL,
  `description` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`permission_id`),
  UNIQUE KEY `uk_permissions_code` (`permission_code`)
) ENGINE=InnoDB AUTO_INCREMENT=67 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `permissions`
--

LOCK TABLES `permissions` WRITE;
/*!40000 ALTER TABLE `permissions` DISABLE KEYS */;
INSERT INTO `permissions` VALUES (1,'APPOINTMENT_VIEW','RECEPTION','Hàng chờ gọi số: Theo dõi hàng chờ khám tại phòng khám'),(2,'APPOINTMENT_MANAGE','RECEPTION','Quản lý lịch hẹn: Xem danh sách, tạo & quản lý lịch hẹn khám'),(3,'PATIENT_PROFILE_MANAGE','RECEPTION','Quản lý khách hàng: Tiếp nhận bệnh nhân & quản lý hồ sơ hành chính'),(4,'CUSTOMER_CARE_MANAGE','RECEPTION','Chăm sóc khách hàng: Quản lý nhắc hẹn sau điều trị & CSKH'),(5,'MEDICAL_RECORD_VIEW','CLINICAL','Hồ sơ bệnh án điện tử (EMR): Xem bệnh án điện tử EMR & lịch sử điều trị'),(7,'TREATMENT_PLAN_MANAGE','CLINICAL','Kế hoạch điều trị: Lập phác đồ điều trị nha khoa nhiều giai đoạn'),(8,'PRESCRIPTION_WRITE','CLINICAL','Đơn thuốc & Dặn dò: Kê đơn thuốc & dặn dò bệnh nhân sau điều trị'),(10,'INVOICE_CREATE','FINANCE','Hóa đơn viện phí: Lập hóa đơn viện phí mới & áp dụng voucher'),(11,'PAYMENT_COLLECT','FINANCE','Lịch sử thanh toán: Thu tiền viện phí, gạch nợ & in biên lai'),(12,'REFUND_MANAGE','FINANCE','Hoàn tiền viện phí: Tiếp nhận & xử lý yêu cầu hoàn tiền dịch vụ'),(15,'SUPPLIER_MANAGE','INVENTORY','NCC & Công nợ: Quản lý danh mục nhà cung cấp & công nợ phải trả'),(16,'SCHEDULE_MY','HR','Lịch trực tuần của tôi: Xem lịch làm việc cá nhân hàng tuần'),(17,'SCHEDULE_MANAGE','HR','Phân ca làm việc: Xếp lịch phân ca tuần cho nhân viên chi nhánh'),(18,'STAFF_MANAGE','HR','Hồ sơ nhân sự: Quản lý danh sách nhân viên, chứng chỉ hành nghề & hợp đồng'),(19,'ACCOUNT_MANAGE','SYSTEM','Danh sách tài khoản: Tạo tài khoản, khóa/mở khóa tài khoản nhân viên'),(20,'ROLE_MANAGE','SYSTEM','Vai trò & Phân quyền: Cấu hình ma trận phân quyền vai trò hệ thống'),(21,'BRANCH_MANAGE','SYSTEM','Quản lý cơ sở: Quản lý danh sách chi nhánh, phòng khám & ghế nha'),(23,'RECEPTION_MEMBERSHIPS','RECEPTION','Thẻ bệnh nhân: Tra cứu thẻ thành viên & điểm tích lũy'),(24,'RECEPTION_CHECKIN','RECEPTION','Tiếp đón & Check-in: Check-in bệnh nhân & phân luồng tiếp đón'),(25,'RECEPTION_DISPATCH','RECEPTION','Điều phối ghế nha (Lễ tân): Bảng Kanban điều phối bệnh nhân vào ghế khám'),(26,'CLINICAL_DAILY_VISITS','CLINICAL','Phiên khám & Chẩn đoán: Xem danh sách ca khám & thực hiện phiên khám'),(27,'CLINICAL_WORKFLOWS','CLINICAL','Quy trình kỹ thuật: Thiết lập & thực hiện quy trình kỹ thuật lâm sàng Bộ Y Tế'),(28,'CLINICAL_DISPATCH','CLINICAL','Điều phối ghế điều trị: Theo dõi & điều phối ca khám ghế nha'),(29,'CLINICAL_PHOTOS','CLINICAL','Ảnh chụp lâm sàng: Xem & tải hình ảnh khoang miệng trước/sau điều trị'),(30,'CLINICAL_XRAY','CLINICAL','Phim X-quang NanoPix: Trình xem và đối chiếu ảnh chụp X-quang'),(31,'CLINICAL_LABO','CLINICAL','Phiếu đặt xưởng Labo: Quản lý phiếu gửi mẫu chế tác răng sứ'),(32,'FINANCE_DASHBOARD','FINANCE','Tổng quan viện phí: Bảng điều khiển tài chính, viện phí & công nợ khách hàng'),(33,'FINANCE_DEBT','FINANCE','Công nợ khách hàng: Theo dõi số dư nợ viện phí & trả góp'),(34,'INVENTORY_STOCK','INVENTORY','Tồn kho vật tư: Tra cứu tồn kho chi nhánh & cảnh báo chạm ngưỡng'),(35,'HR_MY_ATTENDANCE','HR','Chấm công cá nhân: Check-in/Check-out hàng ngày & tra cứu lịch sử công'),(36,'HR_LEAVE_REQUESTS','HR','Yêu cầu nghỉ / Khóa lịch: Gửi đơn xin nghỉ phép & khóa lịch khám cá nhân'),(37,'HR_BRANCH_ATTENDANCE','HR','Chấm công chi nhánh: Bảng tổng hợp chấm công thực tế toàn cơ sở'),(38,'CATALOG_SERVICES','SYSTEM','Danh mục dịch vụ: Quản lý danh mục dịch vụ nha khoa & bảng giá'),(39,'CATALOG_MEDICATIONS','SYSTEM','Danh mục thuốc: Quản lý danh mục thuốc biệt dược & liều dùng'),(40,'CATALOG_ICD10','SYSTEM','Danh mục ICD-10: Quản lý bảng mã bệnh quốc tế ICD-10'),(41,'CATALOG_MEMBERSHIP_TIERS','SYSTEM','Hạng thẻ & Tích điểm: Quản lý hạng thành viên & quy tắc tích điểm'),(42,'CATALOG_PROMOTIONS','SYSTEM','Khuyến mãi & Voucher: Quản lý chương trình ưu đãi & mã giảm giá'),(43,'CATALOG_NEWS','SYSTEM','Bài viết tin tức: Đăng tải bài viết tin tức, kiến thức nha khoa'),(44,'SYSTEM_BANS','SYSTEM','Tài khoản bị cấm bình luận: Quản lý danh sách tài khoản bị khóa bình luận'),(45,'FINANCE_REPORTS','SYSTEM','Tổng quan điều hành (29.1): Báo cáo tổng quan chỉ số điều hành phòng khám'),(46,'SYSTEM_AUDIT','SYSTEM','Nhật ký thao tác: Nhật ký kiểm toán thao tác người dùng hệ thống'),(47,'LABO_SUPPLIERS','CLINICAL','Nhà cung cấp Labo: Quản lý danh sách đối tác xưởng gia công răng sứ'),(48,'LABO_PRICING','CLINICAL','Bảng giá Labo: Quản lý đơn giá gia công phôi sứ & khí cụ nha khoa'),(49,'FINANCE_DEPOSIT','FINANCE','Tiền tạm ứng (Đặt cọc): Quản lý thu/hoàn tiền đặt cọc tạm ứng của bệnh nhân'),(50,'FINANCE_EXPENSES','FINANCE','Chi phí vận hành: Quản lý phiếu chi & chi phí hoạt động phòng khám'),(51,'FINANCE_PAYROLL','FINANCE','Bảng lương nhân sự: Tính lương, phụ cấp và tổng hợp bảng lương tháng'),(52,'FINANCE_PAYROLL_ADVANCES','FINANCE','Tạm ứng lương: Quản lý và phê duyệt yêu cầu tạm ứng lương nhân viên'),(53,'FINANCE_COMMISSION_CONFIG','FINANCE','Cấu hình hoa hồng: Thiết lập tỷ lệ chia hoa hồng thủ thuật bác sĩ/phụ tá'),(54,'FINANCE_OWNER_DISTRIBUTIONS','FINANCE','Phân chia lợi nhuận: Quản lý cổ tức và phân bổ lợi nhuận chủ đầu tư'),(55,'INVENTORY_BATCHES','INVENTORY','Lô & Hạn dùng: Quản lý số lô vật tư và cảnh báo hạn sử dụng'),(56,'INVENTORY_RECEIPT','INVENTORY','Phiếu nhập kho: Lập và quản lý phiếu nhập kho vật tư y tế'),(57,'INVENTORY_ISSUE','INVENTORY','Phiếu xuất kho: Lập và quản lý phiếu xuất kho sử dụng điều trị'),(58,'INVENTORY_TRANSFER','INVENTORY','Điều chuyển kho: Điều chuyển vật tư giữa các chi nhánh cơ sở'),(59,'INVENTORY_MATERIALS','INVENTORY','Danh mục vật tư: Quản lý danh mục mặt hàng vật tư tiêu hao'),(60,'INVENTORY_CATEGORIES','INVENTORY','Nhóm vật tư: Quản lý phân nhóm vật tư và đơn vị tính'),(61,'HR_LEAVE_APPROVE','HR','Duyệt nghỉ phép: Tiếp nhận và phê duyệt đơn xin nghỉ phép/khóa lịch nhân sự'),(62,'CATALOG_SERVICE_CATEGORIES','SYSTEM','Nhóm dịch vụ: Quản lý phân nhóm chuyên khoa dịch vụ nha khoa'),(63,'NEWS_COMMENTS_MODERATE','SYSTEM','Kiểm duyệt bình luận: Kiểm duyệt và quản lý bình luận bài viết tin tức'),(64,'REPORT_FINANCIAL','SYSTEM','Báo cáo Tài chính & Dòng tiền (29.2): Phân tích doanh thu, thực thu và chi phí'),(65,'REPORT_DEBTS','SYSTEM','Báo cáo Công nợ Bệnh nhân: Thống kê và phân tích tuổi nợ viện phí'),(66,'REPORT_OPERATIONAL','SYSTEM','Báo cáo Vận hành & Nguồn khách: Thống kê lượt khám và hiệu suất bác sĩ');
/*!40000 ALTER TABLE `permissions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `point_transactions`
--

DROP TABLE IF EXISTS `point_transactions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `point_transactions` (
  `transaction_id` bigint NOT NULL AUTO_INCREMENT,
  `profile_id` bigint NOT NULL,
  `invoice_id` bigint DEFAULT NULL,
  `transaction_type` enum('ADJUST','EARN','REDEEM') NOT NULL,
  `points` int NOT NULL COMMENT 'Dương = cộng điểm, Âm = tiêu điểm',
  `balance_after` int NOT NULL,
  `reason` varchar(255) NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `payment_id` bigint DEFAULT NULL,
  PRIMARY KEY (`transaction_id`),
  KEY `fk_pt_inv` (`invoice_id`),
  KEY `fk_pt_payment` (`payment_id`),
  KEY `idx_pt_profile` (`profile_id`,`created_at`),
  CONSTRAINT `fk_pt_inv` FOREIGN KEY (`invoice_id`) REFERENCES `invoices` (`invoice_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_pt_payment` FOREIGN KEY (`payment_id`) REFERENCES `payments` (`payment_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_pt_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE RESTRICT,
  CONSTRAINT `FKf9382sdvahiiof0b4jxano31d` FOREIGN KEY (`payment_id`) REFERENCES `payments` (`payment_id`)
) ENGINE=InnoDB AUTO_INCREMENT=52 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `point_transactions`
--

LOCK TABLES `point_transactions` WRITE;
/*!40000 ALTER TABLE `point_transactions` DISABLE KEYS */;
INSERT INTO `point_transactions` VALUES (1,1,NULL,'EARN',50,50,'Tích 50 điểm từ thanh toán 500000 đ','2026-10-24 09:46:38',NULL),(2,1,NULL,'EARN',30,80,'Tích 30 điểm từ thanh toán 300000 đ','2026-10-24 10:25:04',NULL),(3,1,NULL,'EARN',50,130,'Tích 50 điểm từ thanh toán 500000 đ','2026-10-24 10:26:20',NULL),(4,1,NULL,'EARN',50,180,'Tích 50 điểm từ thanh toán 500000 đ','2026-10-24 11:42:52',NULL),(5,1,NULL,'EARN',20,200,'Tích 20 điểm từ thanh toán 200000 đ','2026-10-24 11:43:45',NULL),(6,1,3,'EARN',50,250,'Tích 50 điểm từ thanh toán 500000 đ','2026-10-24 14:02:00',NULL),(7,1,NULL,'EARN',50,300,'Tích 50 điểm từ thanh toán 500000 đ','2026-10-24 14:04:50',NULL),(8,1,NULL,'EARN',10,310,'Tích 10 điểm từ thanh toán 100000 đ','2026-10-26 07:22:57',NULL),(9,2,NULL,'EARN',20,20,'Tích 20 điểm từ thanh toán 200000 đ','2026-10-26 09:01:46',NULL),(10,2,NULL,'EARN',30,50,'Tích 30 điểm từ thanh toán 300000 đ','2026-10-26 09:27:33',NULL),(11,2,NULL,'EARN',10,60,'Tích 10 điểm từ thanh toán 100000 đ','2026-10-26 09:28:17',NULL),(12,2,NULL,'EARN',10,70,'Tích 10 điểm từ thanh toán 100000 đ','2026-10-26 09:34:36',NULL),(13,2,4,'EARN',20,90,'Tích 20 điểm từ thanh toán 200000 đ','2026-10-26 09:39:44',NULL),(14,2,4,'EARN',21,111,'Tích 21 điểm từ thanh toán 210000 đ','2026-10-26 09:54:47',NULL),(15,2,6,'REDEEM',111,0,'Đổi 111 điểm tích lũy thanh toán hóa đơn','2026-10-26 11:20:02',NULL),(16,2,NULL,'EARN',50,50,'Tích 50 điểm từ thanh toán (TU20261026-1C20348D)','2026-10-26 11:30:42',19),(17,2,NULL,'EARN',50,100,'Tích 50 điểm từ thanh toán (TU20261028-F6BBE0B0)','2026-10-28 15:12:24',20),(18,2,7,'EARN',10,110,'Tích 10 điểm từ thanh toán (TT20261028-C5BDC3D7)','2026-10-28 15:12:55',21),(19,2,11,'REDEEM',1000,0,'Đổi 1000 điểm thanh toán hóa đơn HD20261029-3C996261','2026-11-01 22:53:44',NULL),(20,2,11,'EARN',700,700,'Tích 700 điểm từ thanh toán (TT20261101-59CC7BDD)','2026-11-01 22:53:44',22),(21,15,NULL,'EARN',10,10,'Tích 10 điểm từ thanh toán (TU20261105-89D93F3A)','2026-11-05 10:53:20',23),(22,15,NULL,'EARN',400,410,'Tích 400 điểm từ thanh toán (TU20261105-5B6885FA)','2026-11-05 10:53:37',24),(23,15,NULL,'EARN',300,710,'Tích 300 điểm từ thanh toán (TU20261105-4866B8FC)','2026-11-05 10:54:06',25),(24,2,NULL,'EARN',120,820,'Tích 120 điểm từ thanh toán (TU20261105-CCC22431)','2026-11-05 10:56:48',26),(25,15,15,'EARN',160,870,'Tích 160 điểm từ thanh toán (TT20261105-4F6E83BE)','2026-11-05 20:52:32',27),(26,2,13,'EARN',50,870,'Tích 50 điểm từ thanh toán (TT20261105-696883DF)','2026-11-05 21:54:05',28),(27,2,12,'EARN',200,1070,'Tích 200 điểm từ thanh toán (TT20261105-04DCC86C)','2026-11-05 21:54:55',29),(28,2,NULL,'EARN',200,1270,'Tích 200 điểm từ thanh toán (TU20261106-9033E3F4)','2026-11-06 21:02:41',31),(29,15,NULL,'EARN',150,1020,'Tích 150 điểm từ thanh toán (TU20261108-FC93BFD5)','2026-11-08 16:29:02',33),(30,2,16,'EARN',69,1339,'Tích 69 điểm từ thanh toán (TT20261108-83E87DD2)','2026-11-08 16:33:02',35),(31,1,18,'EARN',110,420,'Tích 110 điểm từ thanh toán (TT20261108-CD54F0EF)','2026-11-08 22:25:44',37),(32,14,NULL,'EARN',100,100,'Tích 100 điểm từ thanh toán (TU20261108-316D9D73)','2026-11-08 22:39:41',38),(33,14,NULL,'EARN',200,300,'Tích 200 điểm từ thanh toán (TU20261109-4B198D95)','2026-11-09 22:46:49',40),(34,14,22,'REDEEM',300,0,'Đổi 300 điểm thanh toán hóa đơn HD20261109-60A18B14','2026-11-09 22:55:43',NULL),(35,16,23,'EARN',150,270,'Tích điểm từ thanh toán hóa đơn HD-SEED-001','2026-11-12 19:34:06',42),(36,15,NULL,'EARN',100,1120,'Tích 100 điểm từ thanh toán (TU20261113-69A687C2)','2026-11-13 21:14:08',43),(37,15,24,'EARN',100,1220,'Tích 100 điểm từ thanh toán (TT20261113-E5AFB39B)','2026-11-13 21:14:23',44),(38,2,9,'EARN',50,1389,'Tích 50 điểm từ thanh toán (TT20261119-14F9D38E)','2026-11-19 09:54:17',46),(39,15,NULL,'EARN',1190,2410,'Tích 1190 điểm từ thanh toán (TT20261119-738522C1)','2026-11-19 13:01:03',50),(40,15,NULL,'EARN',15,2425,'Tích 15 điểm từ thanh toán (TT20261119-0EF32E80)','2026-11-19 13:01:07',51),(41,15,NULL,'EARN',160,2585,'Tích 160 điểm từ thanh toán (TT20261119-D9FE17E0)','2026-11-19 13:01:10',52),(42,15,NULL,'EARN',500,3085,'Tích 500 điểm từ thanh toán (TT20261119-8E446865)','2026-11-19 13:01:13',53),(43,15,NULL,'EARN',2550,5635,'Tích 2550 điểm từ thanh toán (TT20261119-0CAF3DE1)','2026-11-19 13:01:18',54),(44,15,NULL,'EARN',160,5795,'Tích 160 điểm từ thanh toán (TT20261119-CA6C495E)','2026-11-19 13:01:21',55),(45,18,NULL,'ADJUST',2000,2450,'đúng chỉ tiêu tích lũy','2026-11-19 14:49:02',NULL),(46,4,27,'EARN',35,35,'Tích 35 điểm từ thanh toán (TT20261125-872E12EC)','2026-11-25 23:03:47',56),(47,33,28,'EARN',90,90,'Tích 90 điểm từ thanh toán (TT20261128-D40FDB7E)','2026-11-28 16:30:41',57),(48,34,29,'EARN',60,60,'Tích 60 điểm từ thanh toán (TT20261128-D00059FA)','2026-11-28 16:30:41',58),(49,35,30,'EARN',45,45,'Tích 45 điểm từ thanh toán (TT20261128-2D2778CB)','2026-11-28 16:30:41',59),(50,36,31,'EARN',240,240,'Tích 240 điểm từ thanh toán (TT20261128-06F15B8C)','2026-11-28 16:30:42',60),(51,37,32,'EARN',65,65,'Tích 65 điểm từ thanh toán (TT20261128-6C550ECA)','2026-11-28 16:30:42',61);
/*!40000 ALTER TABLE `point_transactions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `portal_booking_requests`
--

DROP TABLE IF EXISTS `portal_booking_requests`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `portal_booking_requests` (
  `request_key` varchar(36) NOT NULL,
  `appointment_id` bigint NOT NULL,
  PRIMARY KEY (`request_key`),
  KEY `FK7wd9hrw7q3hcxcpc8n3yd10vm` (`appointment_id`),
  CONSTRAINT `FK7wd9hrw7q3hcxcpc8n3yd10vm` FOREIGN KEY (`appointment_id`) REFERENCES `appointments` (`appointment_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `portal_booking_requests`
--

LOCK TABLES `portal_booking_requests` WRITE;
/*!40000 ALTER TABLE `portal_booking_requests` DISABLE KEYS */;
INSERT INTO `portal_booking_requests` VALUES ('45f403c6-82ce-46da-af1d-dfe4051f5efe',17),('75ba9e13-6629-4bc5-a715-eeb5d705401d',69);
/*!40000 ALTER TABLE `portal_booking_requests` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `prescription_items`
--

DROP TABLE IF EXISTS `prescription_items`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `prescription_items` (
  `item_id` bigint NOT NULL AUTO_INCREMENT,
  `prescription_id` bigint NOT NULL,
  `medication_id` bigint DEFAULT NULL,
  `drug_name` varchar(200) NOT NULL,
  `dosage` varchar(100) NOT NULL,
  `duration_days` int NOT NULL DEFAULT '5',
  `quantity` decimal(6,2) NOT NULL,
  `bought_quantity` decimal(6,2) NOT NULL DEFAULT '0.00',
  `unit` varchar(30) NOT NULL DEFAULT 'Viên',
  `usage_instruction` varchar(255) NOT NULL,
  `unit_price` decimal(15,2) DEFAULT NULL,
  PRIMARY KEY (`item_id`),
  KEY `fk_pi_presc` (`prescription_id`),
  KEY `fk_pi_med` (`medication_id`),
  CONSTRAINT `fk_pi_med` FOREIGN KEY (`medication_id`) REFERENCES `medications` (`medication_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_pi_presc` FOREIGN KEY (`prescription_id`) REFERENCES `prescriptions` (`prescription_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=25 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `prescription_items`
--

LOCK TABLES `prescription_items` WRITE;
/*!40000 ALTER TABLE `prescription_items` DISABLE KEYS */;
INSERT INTO `prescription_items` VALUES (1,1,5,'Thuốc mô phỏng V8 FD550812','DEMO',1,10.00,10.00,'Viên','Chi la du lieu kiem thu, khong dung dieu tri',5000.00),(2,2,4,'giảm đau','DEMO',1,20.00,20.00,'vien','thuoc thu',10000.00),(3,4,5,'Thuốc mô phỏng V8 FD550812','DEMO',1,10.00,10.00,'vien','test thu thuoc 29-10',5000.00),(4,4,4,'giảm đau','DEMO',1,20.00,15.00,'vien','test thu thuoc2',10000.00),(5,5,4,'giảm đau','DEMO',1,10.00,0.00,'vien','testthuoc30-10',10000.00),(6,5,5,'Thuốc mô phỏng V8 FD550812','DEMO',1,10.00,0.00,'vien','testthuoc30-10',5000.00),(7,6,NULL,'Augmentin 1g','Theo chỉ dẫn',5,10.00,10.00,'Viên','Ngày uống 2 lần, mỗi lần 1 viên sáng/chiều sau ăn no',22000.00),(8,6,NULL,'Ibuprofen 400mg','Theo chỉ dẫn',5,8.00,8.00,'Viên','Ngày uống 2 lần, mỗi lần 1 viên sau ăn khi đau',3500.00),(9,6,NULL,'Alphachymotrypsin 4.2mg','Theo chỉ dẫn',5,15.00,15.00,'Viên','Ngậm dưới lưỡi ngày 3 lần, mỗi lần 1 viên sau ăn',3500.00),(10,6,NULL,'Nước súc miệng Kin Gingival 0.12%','Theo chỉ dẫn',5,1.00,1.00,'Chai','Súc miệng nhẹ nhàng từ ngày thứ 2, ngày 2 lần',130000.00),(11,7,5,'Thuốc mô phỏng V8 FD550812','Theo chỉ dẫn',5,100.00,0.00,'Viên','Ngày uống 2-3 lần, mỗi lần 1 viên sau ăn khi đau',5000.00),(12,7,NULL,'Alphachymotrypsin 4.2mg','Theo chỉ dẫn',5,10.00,0.00,'Viên','Ngậm dưới lưỡi ngày 2 lần, mỗi lần 1 viên',3500.00),(13,8,NULL,'Rodogyl','Theo chỉ dẫn',5,20.00,0.00,'Viên','Ngày uống 2 lần, mỗi lần 2 viên trong bữa ăn',7000.00),(14,8,NULL,'Nước súc miệng Kin Gingival 0.12%','Theo chỉ dẫn',5,1.00,0.00,'Chai','Súc miệng ngày 2 lần sau đánh răng sáng và tối',130000.00),(15,9,NULL,'Rodogyl','Theo chỉ dẫn',5,20.00,20.00,'Viên','Ngày uống 2 lần, mỗi lần 2 viên trong bữa ăn',7000.00),(16,9,NULL,'Nước súc miệng Kin Gingival 0.12%','Theo chỉ dẫn',5,1.00,1.00,'Chai','Súc miệng ngày 2 lần sau đánh răng sáng và tối',130000.00),(17,10,NULL,'Augmentin 1g','Theo chỉ dẫn',5,10.00,0.00,'Viên','Ngày uống 2 lần, mỗi lần 1 viên sáng/chiều sau ăn no',22000.00),(18,10,NULL,'Ibuprofen 400mg','Theo chỉ dẫn',5,8.00,0.00,'Viên','Ngày uống 2 lần, mỗi lần 1 viên sau ăn khi đau',3500.00),(19,10,NULL,'Alphachymotrypsin 4.2mg','Theo chỉ dẫn',5,15.00,0.00,'Viên','Ngậm dưới lưỡi ngày 3 lần, mỗi lần 1 viên sau ăn',3500.00),(20,10,NULL,'Nước súc miệng Kin Gingival 0.12%','Theo chỉ dẫn',5,1.00,0.00,'Chai','Súc miệng nhẹ nhàng từ ngày thứ 2, ngày 2 lần',130000.00),(21,11,7,'Augmentin 1g','Ngày 2 lần, mỗi lần 1 viên',5,10.00,10.00,'Viên','Uống sau ăn sáng và tối',25000.00),(22,12,9,'Alpha Choay 4.2mg','Theo chỉ dẫn',5,10.00,0.00,'Viên','Ngậm dưới lưỡi 4 viên/ngày chia 2 lần',3500.00),(23,12,12,'Amoxicillin 500mg','Theo chỉ dẫn',5,5.00,0.00,'Viên','Dữ liệu kiểm thử danh mục.',3000.00),(24,12,4,'giảm đau1','Theo chỉ dẫn',5,10.00,0.00,'Viên','1',5000.00);
/*!40000 ALTER TABLE `prescription_items` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `prescriptions`
--

DROP TABLE IF EXISTS `prescriptions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `prescriptions` (
  `prescription_id` bigint NOT NULL AUTO_INCREMENT,
  `prescription_code` varchar(20) NOT NULL,
  `visit_id` bigint NOT NULL,
  `profile_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `doctor_id` bigint NOT NULL,
  `diagnosis_text` varchar(255) NOT NULL,
  `advice_notes` text COMMENT 'Lời dặn bác sĩ & hướng dẫn chăm sóc',
  `followup_date` date DEFAULT NULL COMMENT 'Hẹn ngày tái khám',
  `status` varchar(30) NOT NULL DEFAULT 'PENDING',
  `purchase_choice` varchar(30) DEFAULT NULL,
  `choice_note` varchar(255) DEFAULT NULL,
  `handled_by` bigint DEFAULT NULL,
  `handled_at` datetime DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `client_request_id` varchar(64) DEFAULT NULL,
  `inventory_deducted` bit(1) DEFAULT NULL,
  PRIMARY KEY (`prescription_id`),
  UNIQUE KEY `uk_presc_code` (`prescription_code`),
  UNIQUE KEY `UKs38r9h5wldfkfwxmgsjegkyog` (`client_request_id`),
  KEY `fk_pr_visit` (`visit_id`),
  KEY `fk_pr_profile` (`profile_id`),
  KEY `fk_pr_branch` (`branch_id`),
  KEY `fk_pr_doctor` (`doctor_id`),
  KEY `fk_presc_handled_by` (`handled_by`),
  CONSTRAINT `fk_pr_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_pr_doctor` FOREIGN KEY (`doctor_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_pr_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_pr_visit` FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_presc_handled_by` FOREIGN KEY (`handled_by`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Đơn thuốc điều trị';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `prescriptions`
--

LOCK TABLES `prescriptions` WRITE;
/*!40000 ALTER TABLE `prescriptions` DISABLE KEYS */;
INSERT INTO `prescriptions` VALUES (1,'DT8-FD550812',13,2,1,1,'Du lieu kiem thu phan mem','Thuoc gia lap, khong su dung dieu tri',NULL,'CLINIC_PURCHASE_COMPLETED','CLINIC',NULL,2,'2026-10-28 23:00:54','2026-10-28 22:41:06',NULL,NULL),(2,'DT8-FD583721',9,2,1,1,'Du lieu kiem thu phan mem','note bac si',NULL,'CLINIC_PURCHASE_COMPLETED','CLINIC',NULL,NULL,NULL,'2026-10-28 22:48:11',NULL,NULL),(4,'DT8-FD583814',9,2,1,1,'test','thuoc test',NULL,'CLINIC_PURCHASE_PARTIAL','CLINIC',NULL,NULL,NULL,'2026-10-29 09:51:09',NULL,NULL),(5,'DT8-FD583815',9,2,1,1,'test thuốc','test1',NULL,'PENDING','CLINIC',NULL,NULL,NULL,'2026-10-30 19:36:22',NULL,NULL),(6,'DT2654558',15,15,1,1,'K01.1 - Răng khôn mọc kẹt / mọc ngầm','Cắn chặt bông gòn trong 45-60 phút. Tuyệt đối không khạc nhổ, không mút chíp vết thương, không súc miệng nước muối trong 24 giờ đầu. Chườm đá lạnh ngoài má ngày đầu giảm sưng. Tái khám cắt chỉ sau 7 ngày.','2026-11-09','CLINIC_PURCHASE_COMPLETED','CLINIC',NULL,NULL,NULL,'2026-11-02 22:17:35',NULL,NULL),(7,'DT6690984',16,15,1,8,'K04.1 - Hoại tử tủy răng','Uống thuốc sau khi ăn no. Nghỉ ngơi hợp lý, tránh thức khuya. Nếu đau tăng hoặc có sốt cao cần liên hệ phòng khám ngay.','2026-11-11','PENDING',NULL,NULL,NULL,NULL,'2026-11-06 19:04:51',NULL,NULL),(8,'DT1241438',19,1,1,8,'K02.1 - Sâu ngà răng','Dùng chỉ tơ nha khoa sau mỗi bữa ăn. Chải răng đúng góc 45 độ dọc thân răng. Uống thuốc đều đặn đủ liệu trình.','2026-11-22','PENDING',NULL,NULL,NULL,NULL,'2026-11-08 22:20:41',NULL,NULL),(9,'DT2282280',21,14,1,8,'K01.1 - Răng khôn mọc kẹt / mọc ngầm','Dùng chỉ tơ nha khoa sau mỗi bữa ăn. Chải răng đúng góc 45 độ dọc thân răng. Uống thuốc đều đặn đủ liệu trình.','2026-11-22','CLINIC_PURCHASE_COMPLETED','CLINIC',NULL,NULL,NULL,'2026-11-08 22:38:02',NULL,NULL),(10,'DT9115358',22,14,1,8,'K01.1 - Răng khôn mọc kẹt / mọc ngầm','Cắn chặt bông gòn trong 45-60 phút. Tuyệt đối không khạc nhổ, không mút chíp vết thương, không súc miệng nước muối trong 24 giờ đầu. Chườm đá lạnh ngoài má ngày đầu giảm sưng. Tái khám cắt chỉ sau 7 ngày.','2026-11-16','EXTERNAL_PURCHASE','EXTERNAL','Bệnh nhân tự mua ngoài tại nhà thuốc tư nhân',3,'2026-11-19 09:52:31','2026-11-09 22:45:15',NULL,NULL),(11,'TOA-SEED-01',23,16,1,9,'[K01.1] Hậu phẫu nhổ răng khôn R48','Cắn gạc 45 phút, chườm lạnh 24h đầu, uống thuốc đúng liều.','2026-11-19','DISPENSED',NULL,NULL,NULL,NULL,'2026-11-12 19:34:05',NULL,NULL),(12,'DT412851',34,19,1,8,'K02.1 - Sâu ngà răng','','2026-11-21','PENDING',NULL,NULL,NULL,NULL,'2026-11-14 19:46:53',NULL,NULL);
/*!40000 ALTER TABLE `prescriptions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `promotions`
--

DROP TABLE IF EXISTS `promotions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `promotions` (
  `promotion_id` bigint NOT NULL AUTO_INCREMENT,
  `promo_code` varchar(30) NOT NULL,
  `promo_name` varchar(200) NOT NULL,
  `branch_id` bigint DEFAULT NULL COMMENT 'NULL = Toàn chuỗi, có giá trị = Chỉ áp dụng tại chi nhánh',
  `promo_type` enum('FIXED_AMOUNT','PERCENTAGE') NOT NULL,
  `discount_value` decimal(15,2) NOT NULL,
  `max_discount_amount` decimal(15,2) DEFAULT NULL,
  `min_bill_amount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `applicable_tier_id` bigint DEFAULT NULL COMMENT 'Điều kiện áp dụng theo hạng thành viên (FT20)',
  `applicable_service_id` bigint DEFAULT NULL COMMENT 'Điều kiện áp dụng theo dịch vụ cụ thể (FT20)',
  `start_date` datetime NOT NULL,
  `end_date` datetime NOT NULL,
  `usage_limit` int DEFAULT NULL COMMENT 'Tổng số lượt sử dụng tối đa (NULL = không giới hạn)',
  `used_count` int NOT NULL DEFAULT '0',
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `description` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`promotion_id`),
  UNIQUE KEY `uk_promo_code` (`promo_code`),
  KEY `fk_promo_branch` (`branch_id`),
  KEY `fk_promo_tier` (`applicable_tier_id`),
  KEY `fk_promo_service` (`applicable_service_id`),
  CONSTRAINT `fk_promo_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_promo_service` FOREIGN KEY (`applicable_service_id`) REFERENCES `services` (`service_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_promo_tier` FOREIGN KEY (`applicable_tier_id`) REFERENCES `membership_tiers` (`tier_id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Chương trình khuyến mãi & Mã giảm giá';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `promotions`
--

LOCK TABLES `promotions` WRITE;
/*!40000 ALTER TABLE `promotions` DISABLE KEYS */;
INSERT INTO `promotions` VALUES (1,'KM_THANG_10','tri ấn khách tháng 10',NULL,'FIXED_AMOUNT',50000.00,NULL,100000.00,NULL,NULL,'2026-10-01 11:53:00','2026-10-31 11:53:00',NULL,0,1,'sinh trong tháng 10'),(2,'CHAOHE2026','Ưu đãi chăm sóc răng miệng 10%',NULL,'PERCENTAGE',10.00,500000.00,1000000.00,NULL,NULL,'2026-10-13 00:00:00','2027-02-10 00:00:00',200,1,1,'Giảm 10% tối đa 500.000đ cho hóa đơn từ 1.000.000đ'),(3,'TRIAN200K','Voucher tri ân 200.000đ',NULL,'FIXED_AMOUNT',200000.00,200000.00,1500000.00,NULL,NULL,'2026-10-28 00:00:00','2027-01-11 00:00:00',100,0,1,'Giảm trực tiếp 200.000đ cho hóa đơn từ 1.500.000đ');
/*!40000 ALTER TABLE `promotions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `queue_tickets`
--

DROP TABLE IF EXISTS `queue_tickets`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `queue_tickets` (
  `ticket_id` bigint NOT NULL AUTO_INCREMENT,
  `visit_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `queue_type` enum('EXAM','PARACLINICAL','PAYMENT','RECEPTION','RESULT_READING','TREATMENT') NOT NULL,
  `queue_date` date NOT NULL,
  `ticket_number` int NOT NULL,
  `is_priority` tinyint(1) NOT NULL DEFAULT '0',
  `display_number` varchar(10) NOT NULL COMMENT '05 | P-01',
  `is_emergency` tinyint(1) NOT NULL DEFAULT '0',
  `priority_score` int NOT NULL DEFAULT '0',
  `status` enum('CALLED','CANCELLED','DONE','IN_SERVICE','PAUSED','WAITING') NOT NULL,
  `issued_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `called_at` datetime DEFAULT NULL,
  `completed_at` datetime DEFAULT NULL,
  `priority_reason` varchar(255) DEFAULT NULL,
  `pause_reason` varchar(255) DEFAULT NULL,
  `paused_at` datetime(6) DEFAULT NULL,
  `resumed_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`ticket_id`),
  UNIQUE KEY `uk_queue_no` (`branch_id`,`queue_date`,`queue_type`,`is_priority`,`ticket_number`),
  KEY `idx_queue_board` (`branch_id`,`queue_date`,`queue_type`,`status`,`priority_score`),
  KEY `fk_qt_visit` (`visit_id`),
  CONSTRAINT `fk_qt_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_qt_visit` FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=42 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Phiếu xếp hàng phòng khám';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `queue_tickets`
--

LOCK TABLES `queue_tickets` WRITE;
/*!40000 ALTER TABLE `queue_tickets` DISABLE KEYS */;
INSERT INTO `queue_tickets` VALUES (1,18,1,'EXAM','2026-11-08',1,0,'01',0,0,'PAUSED','2026-11-08 16:51:40','2026-11-08 22:09:28',NULL,NULL,'Bác sĩ yêu cầu tạm dừng ca khám','2026-11-08 22:12:34.022041',NULL),(2,19,1,'EXAM','2026-11-08',2,0,'02',0,0,'CALLED','2026-11-08 20:43:43','2026-11-08 22:12:36',NULL,NULL,NULL,NULL,NULL),(3,20,1,'EXAM','2026-11-08',3,0,'03',0,0,'DONE','2026-11-08 22:09:13','2026-11-13 20:07:53','2026-11-26 09:31:30',NULL,NULL,NULL,NULL),(4,21,1,'EXAM','2026-11-08',4,0,'04',0,0,'IN_SERVICE','2026-11-08 22:33:12','2026-11-13 20:07:34',NULL,NULL,NULL,NULL,NULL),(5,24,2,'EXAM','2026-11-12',101,0,'S101',0,0,'CANCELLED','2026-11-12 18:54:05','2026-11-12 19:14:05',NULL,NULL,NULL,NULL,NULL),(6,25,2,'EXAM','2026-11-12',101,1,'U101',0,50,'CALLED','2026-11-12 19:14:05','2026-11-12 19:31:05',NULL,'Khách VIP / Ưu tiên',NULL,NULL,NULL),(8,30,498,'EXAM','2026-11-13',1,0,'01',0,0,'CALLED','2026-11-13 19:52:55','2026-11-13 20:11:54',NULL,NULL,NULL,NULL,NULL),(9,31,1,'EXAM','2026-11-13',1,0,'01',0,0,'CANCELLED','2026-11-13 19:59:21','2026-11-13 19:59:32',NULL,NULL,NULL,NULL,NULL),(10,32,498,'EXAM','2026-11-13',2,1,'02',1,100,'CALLED','2026-11-13 20:12:05','2026-11-13 20:14:20',NULL,'Ca cấp cứu đau răng cấp tính cần xử lý ngay',NULL,NULL,NULL),(11,33,498,'EXAM','2026-11-13',2,0,'02',0,50,'CANCELLED','2026-11-13 20:30:42',NULL,NULL,'Bệnh nhân cao tuổi (trên 65 tuổi) cần hỗ trợ',NULL,NULL,NULL),(12,34,1,'EXAM','2026-11-14',1,0,'01',0,0,'DONE','2026-11-14 11:34:01','2026-11-14 11:50:38','2026-11-14 16:25:52',NULL,NULL,NULL,NULL),(13,35,498,'EXAM','2026-11-14',1,0,'01',0,0,'WAITING','2026-11-14 16:46:30',NULL,NULL,NULL,NULL,NULL,NULL),(14,37,498,'EXAM','2026-11-20',1,1,'P-01',0,75,'CALLED','2026-11-20 09:20:49','2026-11-20 10:51:00',NULL,'Cấp số khám tại bàn điều phối',NULL,NULL,NULL),(15,38,498,'EXAM','2026-11-20',2,1,'P-02',0,75,'CANCELLED','2026-11-20 09:20:51',NULL,NULL,'Cấp số khám tại bàn điều phối',NULL,NULL,NULL),(16,39,1,'EXAM','2026-11-20',1,0,'01',0,25,'DONE','2026-11-20 12:34:46','2026-11-20 12:34:46','2026-11-20 12:38:47','LATE_BOOKING: Bệnh nhân đặt lịch hẹn check-in trễ giờ',NULL,NULL,NULL),(17,40,1,'EXAM','2026-11-20',2,0,'02',0,25,'DONE','2026-11-20 12:36:41','2026-11-20 12:38:47','2026-11-20 14:04:18','LATE_BOOKING: Bệnh nhân đặt lịch hẹn check-in trễ giờ',NULL,NULL,NULL),(18,41,1,'EXAM','2026-11-20',3,0,'03',0,25,'WAITING','2026-11-20 13:59:35',NULL,NULL,'LATE_BOOKING: Bệnh nhân đặt lịch hẹn check-in trễ giờ',NULL,NULL,NULL),(19,42,1,'EXAM','2026-11-20',4,0,'04',0,25,'CANCELLED','2026-11-20 14:00:14',NULL,NULL,'LATE_BOOKING: Bệnh nhân đặt lịch hẹn check-in trễ giờ',NULL,NULL,NULL),(20,43,1,'EXAM','2026-11-20',5,0,'05',0,25,'CANCELLED','2026-11-20 14:04:47','2026-11-20 14:04:47',NULL,'LATE_BOOKING: Bệnh nhân đặt lịch hẹn check-in trễ giờ',NULL,NULL,NULL),(21,44,1,'EXAM','2026-11-20',6,0,'06',0,25,'WAITING','2026-11-20 14:05:02',NULL,NULL,'LATE_BOOKING: Bệnh nhân đặt lịch hẹn check-in trễ giờ',NULL,NULL,NULL),(22,45,1,'EXAM','2026-11-20',7,0,'07',0,25,'CANCELLED','2026-11-20 14:07:44',NULL,NULL,'LATE_BOOKING: Bệnh nhân đặt lịch hẹn check-in trễ giờ',NULL,NULL,NULL),(23,46,1,'EXAM','2026-11-21',1,0,'01',0,25,'CANCELLED','2026-11-21 15:15:14','2026-11-21 15:29:11',NULL,'LATE_BOOKING: Bệnh nhân đặt lịch hẹn check-in trễ giờ',NULL,NULL,NULL),(24,47,1,'EXAM','2026-11-21',2,1,'02',1,100,'DONE','2026-11-21 15:15:18','2026-11-21 15:29:11','2026-11-22 10:09:52','Ca cấp cứu đau răng cấp tính cần xử lý ngay',NULL,NULL,NULL),(25,48,1,'EXAM','2026-11-21',2,0,'02',0,25,'CANCELLED','2026-11-21 15:21:15',NULL,NULL,'LATE_BOOKING: Bệnh nhân đặt lịch hẹn check-in trễ giờ',NULL,NULL,NULL),(26,49,1,'EXAM','2026-11-22',1,0,'01',0,25,'DONE','2026-11-22 08:11:23','2026-11-22 08:11:23','2026-11-22 10:10:51','LATE_BOOKING: Bệnh nhân đặt lịch hẹn check-in trễ giờ',NULL,NULL,NULL),(27,57,1,'EXAM','2026-11-22',2,0,'02',0,25,'DONE','2026-11-22 11:22:28','2026-11-22 11:22:28','2026-11-26 09:31:30','LATE_BOOKING: Bệnh nhân đặt lịch hẹn check-in trễ giờ',NULL,NULL,NULL),(28,58,1,'EXAM','2026-11-25',1,0,'01',0,25,'DONE','2026-11-25 22:30:26','2026-11-25 22:30:26','2026-11-25 23:01:51','LATE_BOOKING: Bệnh nhân đặt lịch hẹn check-in trễ giờ',NULL,NULL,NULL),(29,59,1,'EXAM','2026-11-25',2,0,'02',0,25,'CANCELLED','2026-11-25 22:34:53','2026-11-25 23:02:09',NULL,'LATE_BOOKING: Bệnh nhân đặt lịch hẹn check-in trễ giờ',NULL,NULL,NULL),(30,60,1,'EXAM','2026-11-26',1,0,'01',0,25,'CANCELLED','2026-11-26 10:53:50','2026-11-26 10:53:50',NULL,'LATE_BOOKING: Bệnh nhân đặt lịch hẹn check-in trễ giờ',NULL,NULL,NULL),(31,61,1,'EXAM','2026-11-28',1,0,'01',0,50,'DONE','2026-11-28 16:06:38','2026-11-28 16:06:38','2026-11-28 17:49:25','Lịch hẹn linh hoạt trong buổi',NULL,NULL,NULL),(32,62,499,'EXAM','2026-11-28',1,0,'01',0,50,'DONE','2026-11-28 16:29:26',NULL,'2026-11-28 16:30:38',NULL,NULL,NULL,NULL),(33,63,499,'EXAM','2026-11-28',2,0,'02',0,50,'DONE','2026-11-28 16:29:26',NULL,'2026-11-28 16:30:38',NULL,NULL,NULL,NULL),(34,64,499,'EXAM','2026-11-28',3,0,'03',0,50,'DONE','2026-11-28 16:29:27',NULL,'2026-11-28 16:30:39',NULL,NULL,NULL,NULL),(35,65,499,'EXAM','2026-11-28',4,0,'04',0,50,'DONE','2026-11-28 16:29:27',NULL,'2026-11-28 16:30:39',NULL,NULL,NULL,NULL),(36,66,499,'EXAM','2026-11-28',5,0,'05',0,50,'DONE','2026-11-28 16:29:28',NULL,'2026-11-28 16:30:40',NULL,NULL,NULL,NULL),(37,67,498,'EXAM','2026-11-28',1,0,'01',0,50,'CANCELLED','2026-11-28 16:40:29',NULL,NULL,NULL,NULL,NULL,NULL),(38,68,499,'EXAM','2026-11-28',6,0,'06',0,50,'CANCELLED','2026-11-28 16:41:24',NULL,NULL,NULL,NULL,NULL,NULL),(39,69,499,'EXAM','2026-11-28',7,0,'07',0,50,'CANCELLED','2026-11-28 17:23:40','2026-11-28 17:23:40',NULL,NULL,NULL,NULL,NULL),(40,70,1,'EXAM','2026-11-28',2,0,'02',0,50,'CANCELLED','2026-11-28 17:44:19','2026-11-28 18:00:04',NULL,'Lịch hẹn linh hoạt trong buổi',NULL,NULL,NULL),(41,71,1,'EXAM','2026-11-28',3,0,'03',0,50,'CANCELLED','2026-11-28 17:59:53',NULL,NULL,'Lịch hẹn linh hoạt trong buổi','Chờ tài nguyên: Chưa có phòng/ghế/thiết bị phù hợp khả dụng',NULL,NULL);
/*!40000 ALTER TABLE `queue_tickets` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `reception_checkin_keys`
--

DROP TABLE IF EXISTS `reception_checkin_keys`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `reception_checkin_keys` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `request_key` varchar(36) NOT NULL,
  `visit_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_reception_checkin_key` (`request_key`),
  UNIQUE KEY `uk_reception_checkin_visit` (`visit_id`),
  CONSTRAINT `FKayr0dr6ro8kilfuysegb37ff6` FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`)
) ENGINE=InnoDB AUTO_INCREMENT=38 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `reception_checkin_keys`
--

LOCK TABLES `reception_checkin_keys` WRITE;
/*!40000 ALTER TABLE `reception_checkin_keys` DISABLE KEYS */;
INSERT INTO `reception_checkin_keys` VALUES (1,'2026-11-06 18:41:12.351111','0b1d65af-a89e-4688-9677-d05f0ab45c69',16),(2,'2026-11-06 19:56:00.446670','bbe35b44-f5c6-4c0f-a9d5-50aaf5f6d8f0',17),(3,'2026-11-08 15:02:11.808105','5f39fb18-fe80-48c2-993d-4f4a0fc626c3',18),(4,'2026-11-08 20:43:17.597735','d64c1ce6-7e23-41f7-b52d-b4137e7d4926',19),(5,'2026-11-08 22:07:39.751532','784b8d2a-843d-4f76-873b-96bd25f220a9',20),(6,'2026-11-08 22:32:51.295329','aedc681b-40ce-4a42-9783-44acfced6edb',21),(7,'2026-11-09 14:46:27.252422','3117fa4b-0765-45b2-ac15-aa4fc72492d2',22),(8,'2026-11-13 19:52:50.981375','e823d055-e37e-4f68-afb2-56c0f0203ee2',30),(9,'2026-11-13 19:59:15.978758','dddb3eca-de89-47ef-9ef4-299ded4ecc6c',31),(10,'2026-11-13 20:11:34.004155','661907a3-abae-4042-9248-5e0c7fc3f3bd',32),(11,'2026-11-13 20:30:38.222854','38d48e61-d3b2-4963-b414-74ef6088c665',33),(12,'2026-11-14 11:33:54.349081','b4183e13-b745-4ddd-8253-0fa907c92fcd',34),(13,'2026-11-14 16:39:47.138447','ab4cb5f9-cbd2-43ab-9e1c-37fcf5453b71',35),(14,'2026-11-14 16:41:09.502576','6523c8b2-46cb-4345-b4e1-68f8c4862666',36),(15,'2026-11-20 09:19:49.095929','6f9726ef-1b0b-4b15-b26d-1cdf1275049f',37),(16,'2026-11-20 09:20:06.774556','8f21822f-87a0-44b7-94ad-1b7e33cdba63',38),(17,'2026-11-20 12:34:42.051710','686da711-4dab-432c-83cd-8e15da414716',39),(18,'2026-11-20 12:36:41.024459','ba566a4d-7dcc-4db2-b7fe-1d831d3a6e75',40),(19,'2026-11-20 13:59:35.009273','7be85192-13fa-4a9a-a70c-c9018ceed19c',41),(20,'2026-11-20 14:00:13.812926','4c6292dc-9d3e-423c-9979-873378c0644b',42),(21,'2026-11-20 14:04:46.878134','a74e856f-7621-42a0-a80f-26210a461a2f',43),(22,'2026-11-20 14:05:01.595308','ce4eaa46-c08e-4d04-a52a-83b0cb95b282',44),(23,'2026-11-20 14:07:44.399291','773035c0-0b59-45dd-be08-6066f2b7a8d4',45),(24,'2026-11-21 15:15:13.652843','8ce6711e-49ff-49be-9df6-2af77244411d',46),(25,'2026-11-21 15:15:18.388625','0307e37f-eed4-4dd0-b23e-de76ac1e9d9f',47),(26,'2026-11-21 15:21:14.763771','a9beb4c7-6100-479a-a718-3da70346616a',48),(27,'2026-11-22 08:11:23.222505','1755ce9f-ac44-4be7-b69d-db53938c168f',49),(28,'2026-11-22 11:22:27.704404','10a334dc-6da8-47c7-a9fe-f02e88073707',57),(29,'2026-11-25 22:30:25.690150','fa6d4ff6-b6a4-4115-9298-8ebefb6538f7',58),(30,'2026-11-25 22:34:52.637151','76853984-72b7-4eac-ace7-40ae7f54f04f',59),(31,'2026-11-26 10:53:49.620434','8ff0dc08-0ee6-439b-ab9f-630a94ca4062',60),(32,'2026-11-28 16:06:37.641128','d569ab29-796b-4d4b-86d8-3ac89b95b483',61),(33,'2026-11-28 16:40:28.889877','35fb5cd6-7792-4ba3-a4d2-c2ec8499b958',67),(34,'2026-11-28 16:41:24.118392','114fee53-bdd4-46f3-a8d1-9ff9c4cb81d0',68),(35,'2026-11-28 17:23:39.890373','96bfa06e-1f3a-487e-a5e7-7d09659de2fe',69),(36,'2026-11-28 17:44:19.373590','eb3c2774-23d6-4338-b5d7-918e17ae9a57',70),(37,'2026-11-28 17:59:53.125151','42fead6a-b1a0-4748-abfb-030cae212f8b',71);
/*!40000 ALTER TABLE `reception_checkin_keys` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `refunds`
--

DROP TABLE IF EXISTS `refunds`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `refunds` (
  `refund_id` bigint NOT NULL AUTO_INCREMENT,
  `refund_code` varchar(30) NOT NULL,
  `invoice_id` bigint DEFAULT NULL,
  `profile_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `amount` decimal(15,2) NOT NULL,
  `refund_method` enum('BANK_TRANSFER','CASH') NOT NULL,
  `reason` varchar(500) NOT NULL,
  `refunded_by` bigint NOT NULL,
  `refunded_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `idempotency_key` varchar(100) DEFAULT NULL,
  `reduce_invoice_total` bit(1) NOT NULL,
  `signature_url` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`refund_id`),
  UNIQUE KEY `uk_ref_code` (`refund_code`),
  UNIQUE KEY `uk_ref_idempotency` (`idempotency_key`),
  KEY `fk_ref_inv` (`invoice_id`),
  KEY `fk_ref_profile` (`profile_id`),
  KEY `fk_ref_branch` (`branch_id`),
  KEY `fk_ref_staff` (`refunded_by`),
  CONSTRAINT `fk_ref_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_ref_inv` FOREIGN KEY (`invoice_id`) REFERENCES `invoices` (`invoice_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_ref_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_ref_staff` FOREIGN KEY (`refunded_by`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `refunds`
--

LOCK TABLES `refunds` WRITE;
/*!40000 ALTER TABLE `refunds` DISABLE KEYS */;
INSERT INTO `refunds` VALUES (1,'HT100001',NULL,1,1,200000.00,'CASH','Hoàn trả tiền chênh lệch sau điều chỉnh giảm giá đặc biệt',1,'2026-10-23 17:30:24',NULL,_binary '\0',NULL),(2,'HT20261024-7E18CF34',NULL,1,1,300000.00,'CASH','1 (Hoàn tiền từ số dư ví tạm ứng)',2,'2026-10-24 10:31:48',NULL,_binary '\0',NULL),(3,'HT20261024-6007A084',NULL,1,1,500000.00,'CASH','tiền thừa (Hoàn tiền từ số dư ví tạm ứng)',2,'2026-10-24 14:05:48',NULL,_binary '\0',NULL),(4,'HT20261026-4E59BB02',4,2,1,100000.00,'CASH','1',2,'2026-10-26 09:53:42',NULL,_binary '\0',NULL),(5,'HT20261026-1214644C',4,2,1,100000.00,'CASH','12',2,'2026-10-26 09:54:12',NULL,_binary '\0',NULL),(6,'HT20261026-B730427E',NULL,2,1,100000.00,'CASH','1 (Hoàn tiền từ số dư ví tạm ứng)',2,'2026-10-26 09:54:22',NULL,_binary '\0',NULL),(7,'HT20261026-588B8DEA',NULL,2,1,100000.00,'CASH','123 (Hoàn tiền từ số dư ví tạm ứng)',2,'2026-10-26 09:56:46',NULL,_binary '\0',NULL),(8,'HT-SEED-001',23,16,1,100000.00,'CASH','Hoàn tiền chênh lệch chi phí vật tư phụ',12,'2026-11-12 19:34:06','IDEMP-HT-SEED-001',_binary '\0',NULL);
/*!40000 ALTER TABLE `refunds` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `role_permissions`
--

DROP TABLE IF EXISTS `role_permissions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `role_permissions` (
  `role_id` bigint NOT NULL,
  `permission_id` bigint NOT NULL,
  PRIMARY KEY (`role_id`,`permission_id`),
  KEY `fk_rp_permission` (`permission_id`),
  CONSTRAINT `fk_rp_permission` FOREIGN KEY (`permission_id`) REFERENCES `permissions` (`permission_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_rp_role` FOREIGN KEY (`role_id`) REFERENCES `roles` (`role_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `role_permissions`
--

LOCK TABLES `role_permissions` WRITE;
/*!40000 ALTER TABLE `role_permissions` DISABLE KEYS */;
INSERT INTO `role_permissions` VALUES (1,1),(2,1),(3,1),(1,2),(3,2),(1,3),(3,3),(1,4),(2,4),(3,4),(1,5),(2,5),(1,7),(2,7),(1,8),(2,8),(1,10),(4,10),(1,11),(4,11),(1,12),(4,12),(1,15),(7,15),(2,16),(3,16),(4,16),(7,16),(1,17),(1,18),(1,19),(1,20),(1,21),(1,23),(2,23),(3,23),(1,24),(3,24),(1,25),(3,25),(1,26),(2,26),(1,27),(2,27),(1,28),(2,28),(1,29),(2,29),(1,30),(2,30),(1,31),(2,31),(1,32),(4,32),(1,33),(4,33),(1,34),(7,34),(2,35),(3,35),(4,35),(7,35),(2,36),(4,36),(1,37),(1,38),(1,39),(1,40),(1,41),(1,42),(1,43),(1,44),(1,45),(4,45),(1,46),(1,47),(1,48),(1,49),(1,50),(1,51),(1,52),(1,53),(1,54),(1,55),(7,55),(1,56),(7,56),(1,57),(7,57),(1,58),(7,58),(1,59),(7,59),(1,60),(7,60),(1,61),(1,62),(1,63),(1,64),(1,65),(1,66);
/*!40000 ALTER TABLE `role_permissions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `roles`
--

DROP TABLE IF EXISTS `roles`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `roles` (
  `role_id` bigint NOT NULL AUTO_INCREMENT,
  `role_name` varchar(50) NOT NULL,
  `display_name` varchar(100) DEFAULT NULL,
  `description` varchar(255) DEFAULT NULL,
  `is_system` tinyint(1) NOT NULL DEFAULT '0',
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`role_id`),
  UNIQUE KEY `uk_roles_role_name` (`role_name`)
) ENGINE=InnoDB AUTO_INCREMENT=8 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Vai trò hệ thống';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `roles`
--

LOCK TABLES `roles` WRITE;
/*!40000 ALTER TABLE `roles` DISABLE KEYS */;
INSERT INTO `roles` VALUES (1,'ADMIN','Quản trị hệ thống','Toàn quyền quản trị chuỗi phòng khám',1,1),(2,'BAC_SI','Bác sĩ nha khoa','Khám, chẩn đoán, điều trị, kê đơn',1,1),(3,'LE_TAN','Lễ tân','Tiếp đón, xếp hàng, đặt lịch hẹn',1,1),(4,'KE_TOAN','Thu ngân / Kế toán','Xuất hóa đơn, thu chi, công nợ',1,1),(5,'BENH_NHAN','Bệnh nhân','Người dùng cổng thông tin bệnh nhân',1,1),(7,'QUAN_LY_KHO','Quản lý kho vật tư','Quản lý tồn kho vật tư nha khoa, phiếu nhập/xuất kho và danh mục nhà cung cấp.',1,1);
/*!40000 ALTER TABLE `roles` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `rooms`
--

DROP TABLE IF EXISTS `rooms`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `rooms` (
  `room_id` bigint NOT NULL AUTO_INCREMENT,
  `branch_id` bigint NOT NULL,
  `room_code` varchar(20) NOT NULL,
  `room_name` varchar(100) NOT NULL,
  `room_type` enum('EXAM','LAB','OTHER','TREATMENT','XRAY') NOT NULL,
  `status` enum('ACTIVE','INACTIVE','MAINTENANCE') NOT NULL,
  `floor_label` varchar(50) DEFAULT NULL,
  `floor_order` int NOT NULL,
  `zone_label` varchar(50) DEFAULT NULL,
  PRIMARY KEY (`room_id`),
  UNIQUE KEY `uk_room` (`branch_id`,`room_code`),
  CONSTRAINT `fk_room_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `rooms`
--

LOCK TABLES `rooms` WRITE;
/*!40000 ALTER TABLE `rooms` DISABLE KEYS */;
INSERT INTO `rooms` VALUES (1,1,'P101','Phòng Khám Tổng quát 1','EXAM','ACTIVE',NULL,0,NULL),(2,1,'P102','Phòng Điều trị & Tiểu phẫu','TREATMENT','ACTIVE',NULL,0,NULL),(3,1,'P103','Phòng Chỉnh nha & Thẩm mỹ','TREATMENT','ACTIVE',NULL,0,NULL),(4,1,'P104','Phòng Chụp X-Quang NanoPix','XRAY','ACTIVE',NULL,0,NULL),(5,2,'P201','Phòng Khám Tổng quát Đống Đa','EXAM','ACTIVE',NULL,0,NULL),(6,2,'P202','Phòng Điều trị Đống Đa','TREATMENT','ACTIVE',NULL,0,NULL),(7,498,'P301','Phòng Khám Cầu Giấy','EXAM','ACTIVE',NULL,0,NULL),(8,499,'P101','phòng 101','EXAM','ACTIVE','Tầng 1',1,NULL),(9,499,'P102','phòng 102','TREATMENT','ACTIVE','Tầng 1',1,NULL),(10,499,'P103','phòng 103','XRAY','ACTIVE','Tầng 1',1,NULL);
/*!40000 ALTER TABLE `rooms` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `salary_advance_allocations`
--

DROP TABLE IF EXISTS `salary_advance_allocations`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `salary_advance_allocations` (
  `allocation_id` bigint NOT NULL AUTO_INCREMENT,
  `allocated_amount` decimal(15,2) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `status` enum('RELEASED','RESERVED','SETTLED') NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `advance_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  PRIMARY KEY (`allocation_id`),
  KEY `idx_saa_advance` (`advance_id`),
  KEY `idx_saa_item` (`item_id`),
  CONSTRAINT `FK39ga3sekf4h94ibdm5f1y8xmx` FOREIGN KEY (`item_id`) REFERENCES `payroll_items` (`item_id`),
  CONSTRAINT `FK6k94a1iulp1t0plng3xc6jbsk` FOREIGN KEY (`advance_id`) REFERENCES `salary_advances` (`advance_id`)
) ENGINE=InnoDB AUTO_INCREMENT=23 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `salary_advance_allocations`
--

LOCK TABLES `salary_advance_allocations` WRITE;
/*!40000 ALTER TABLE `salary_advance_allocations` DISABLE KEYS */;
INSERT INTO `salary_advance_allocations` VALUES (9,1000000.00,'2026-06-25 08:00:00.000000','SETTLED','2026-06-28 10:00:00.000000',7,17),(16,200000.00,'2026-11-08 23:26:12.403518','RESERVED','2026-11-08 23:26:12.403518',12,43),(17,4600000.00,'2026-11-08 23:26:12.404237','RESERVED','2026-11-08 23:26:12.404237',14,43),(18,500000.00,'2026-11-12 19:34:06.000000','RESERVED','2026-11-12 19:34:06.000000',15,47),(19,400000.00,'2026-11-12 19:53:40.887536','RESERVED','2026-11-12 19:53:40.887536',13,49),(20,1000000.00,'2026-11-12 19:53:40.892614','RESERVED','2026-11-12 19:53:40.892614',10,50),(22,2400000.00,'2026-11-20 13:40:05.545422','RESERVED','2026-11-20 13:40:05.545422',14,62);
/*!40000 ALTER TABLE `salary_advance_allocations` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `salary_advances`
--

DROP TABLE IF EXISTS `salary_advances`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `salary_advances` (
  `advance_id` bigint NOT NULL AUTO_INCREMENT,
  `advance_code` varchar(30) NOT NULL,
  `allocated_amount` decimal(15,2) NOT NULL,
  `amount` decimal(15,2) NOT NULL,
  `approved_at` datetime(6) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `notes` varchar(500) DEFAULT NULL,
  `paid_at` datetime(6) DEFAULT NULL,
  `payment_method` enum('BANK_TRANSFER','CASH') NOT NULL,
  `reason` varchar(500) NOT NULL,
  `remaining_amount` decimal(15,2) NOT NULL,
  `status` enum('APPROVED','PAID','PENDING','REJECTED','SETTLED') NOT NULL,
  `approved_by` bigint DEFAULT NULL,
  `branch_id` bigint NOT NULL,
  `created_by` bigint NOT NULL,
  `staff_id` bigint NOT NULL,
  PRIMARY KEY (`advance_id`),
  UNIQUE KEY `uk_adv_code` (`advance_code`),
  KEY `idx_adv_staff_status` (`staff_id`,`status`),
  KEY `idx_adv_branch_date` (`branch_id`,`paid_at`),
  KEY `FK9lq61ir3m1g2vr6htxqjhqh7n` (`created_by`),
  KEY `FKa5ef5pmb3ur3yp146t6blaa0l` (`approved_by`),
  CONSTRAINT `FK8wbr57qe7xryvcvl97pk8031o` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`),
  CONSTRAINT `FK9lq61ir3m1g2vr6htxqjhqh7n` FOREIGN KEY (`created_by`) REFERENCES `users` (`user_id`),
  CONSTRAINT `FKa5ef5pmb3ur3yp146t6blaa0l` FOREIGN KEY (`approved_by`) REFERENCES `users` (`user_id`),
  CONSTRAINT `FKeuhfvcvdc4xj08x6ccomo9ah2` FOREIGN KEY (`approved_by`) REFERENCES `staff_profiles` (`staff_id`),
  CONSTRAINT `FKpny9jltkw1ix8k3tu9mlda4hq` FOREIGN KEY (`staff_id`) REFERENCES `staff_profiles` (`staff_id`)
) ENGINE=InnoDB AUTO_INCREMENT=16 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `salary_advances`
--

LOCK TABLES `salary_advances` WRITE;
/*!40000 ALTER TABLE `salary_advances` DISABLE KEYS */;
INSERT INTO `salary_advances` VALUES (5,'TU1793426846974',0.00,11000000.00,NULL,'2026-10-31 13:07:26.975809','3 | Từ chối: 1',NULL,'CASH','231',11000000.00,'REJECTED',NULL,1,4,2),(6,'TU1793426868022',0.00,100000.00,NULL,'2026-10-31 13:07:48.022694','4 | Từ chối: 4',NULL,'CASH','123',100000.00,'REJECTED',NULL,1,4,4),(7,'D26B1-TU-SETTLED',1000000.00,1000000.00,'2026-06-11 09:00:00.000000','2026-06-10 08:00:00.000000','Dữ liệu DEMO tài chính 2026','2026-06-12 10:00:00.000000','BANK_TRANSFER','Tạm ứng tháng 6 - sẽ được cấn đủ vào lương',0.00,'SETTLED',1,1,1,7),(8,'D26B1-TU-PENDING',0.00,500000.00,'2026-11-01 12:18:51.479698','2026-09-10 08:00:00.000000','Dữ liệu DEMO tài chính 2026',NULL,'BANK_TRANSFER','Đề nghị tạm ứng để chi sinh hoạt',500000.00,'APPROVED',NULL,1,1,7),(9,'D26B1-TU-APPROVED',0.00,800000.00,'2026-09-12 09:00:00.000000','2026-09-11 08:00:00.000000','Dữ liệu DEMO tài chính 2026',NULL,'BANK_TRANSFER','Tạm ứng đã duyệt, chờ kế toán chi',800000.00,'APPROVED',1,1,1,7),(10,'D26B1-TU-PAID',0.00,1000000.00,'2026-09-13 09:00:00.000000','2026-09-12 08:00:00.000000','Dữ liệu DEMO tài chính 2026','2026-09-14 10:00:00.000000','BANK_TRANSFER','Tạm ứng đã nhận, chờ cấn vào kỳ lương tiếp theo',1000000.00,'PAID',1,1,1,7),(11,'D26B1-TU-REJECTED',0.00,300000.00,NULL,'2026-09-13 08:00:00.000000','Dữ liệu DEMO tài chính 2026 | Từ chối: Cần bổ sung thông tin trước khi duyệt',NULL,'BANK_TRANSFER','Yêu cầu tạm ứng chưa đủ thông tin',300000.00,'REJECTED',NULL,1,1,7),(12,'TU1793455653019',0.00,200000.00,'2026-10-31 21:07:36.061547','2026-10-31 21:07:33.019254','','2026-10-31 21:20:19.883433','CASH','tien cơm',200000.00,'PAID',NULL,1,4,2),(13,'TU1793887451512',0.00,400000.00,'2026-11-05 21:04:22.169866','2026-11-05 21:04:11.512883','','2026-11-06 18:19:10.025817','CASH','cơm',400000.00,'PAID',NULL,1,4,4),(14,'TU1793972121994',0.00,7000000.00,'2026-11-06 20:35:23.242145','2026-11-06 20:35:21.995813','','2026-11-06 20:35:25.791069','CASH','ốm',7000000.00,'PAID',4,1,4,2),(15,'TU-SEED-001',0.00,2000000.00,NULL,'2026-11-12 19:34:06.000000','Đơn tạm ứng chờ duyệt',NULL,'BANK_TRANSFER','Tạm ứng lương giữa tháng',2000000.00,'PENDING',NULL,1,262,11);
/*!40000 ALTER TABLE `salary_advances` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `service_categories`
--

DROP TABLE IF EXISTS `service_categories`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `service_categories` (
  `category_id` bigint NOT NULL AUTO_INCREMENT,
  `category_code` varchar(30) NOT NULL,
  `category_name` varchar(150) NOT NULL,
  `category_type` enum('CONSULTATION','LAB','PROCEDURE','PRODUCT','XRAY') NOT NULL,
  `display_order` int NOT NULL DEFAULT '0',
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`category_id`),
  UNIQUE KEY `uk_svc_cat_code` (`category_code`)
) ENGINE=InnoDB AUTO_INCREMENT=31 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `service_categories`
--

LOCK TABLES `service_categories` WRITE;
/*!40000 ALTER TABLE `service_categories` DISABLE KEYS */;
INSERT INTO `service_categories` VALUES (4,'THU_THUAT','Thủ thuật nha khoa','PROCEDURE',0,1),(6,'TEST1','test1','LAB',0,0),(7,'NHOM-FT21-DEMO','Nhóm kiểm thử hóa đơn','PROCEDURE',99,0),(8,'CAN_LAM_SANG','Cận lâm sàng & Chẩn đoán hình ảnh','XRAY',6,1),(9,'CAT_EXAM','Khám & Tư vấn','CONSULTATION',1,1),(10,'CAT_XRAY','Chẩn đoán hình ảnh X-quang','XRAY',2,1),(11,'CAT_ENDO','Điều trị tủy & Trám răng','PROCEDURE',3,1),(12,'CAT_SURG','Nhổ răng & Tiểu phẫu','PROCEDURE',4,1),(13,'CAT_PROSTH','Phục hình răng sứ & Labo','PROCEDURE',5,1),(14,'CAT_ORTHO','Chỉnh nha - Niềng răng','PROCEDURE',6,1),(15,'CAT_AESTH','Tẩy trắng & Nha khoa thẩm mỹ','PROCEDURE',8,1),(21,'CAT_PEDO','Răng trẻ em','PROCEDURE',10,1),(22,'CAT_DENTURE','Hàm tháo lắp','PROCEDURE',11,1);
/*!40000 ALTER TABLE `service_categories` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `service_combo_items`
--

DROP TABLE IF EXISTS `service_combo_items`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `service_combo_items` (
  `combo_item_id` bigint NOT NULL AUTO_INCREMENT,
  `default_quantity` int NOT NULL,
  `notes` varchar(255) DEFAULT NULL,
  `sequence_order` int NOT NULL,
  `combo_id` bigint NOT NULL,
  `service_id` bigint NOT NULL,
  PRIMARY KEY (`combo_item_id`),
  KEY `FKbi44yuswyvtrtg66u9oxykbxa` (`combo_id`),
  KEY `FK3txobu89gyy3j56yr4vx1hd4t` (`service_id`),
  CONSTRAINT `FK3txobu89gyy3j56yr4vx1hd4t` FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`),
  CONSTRAINT `FKbi44yuswyvtrtg66u9oxykbxa` FOREIGN KEY (`combo_id`) REFERENCES `service_combos` (`combo_id`)
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `service_combo_items`
--

LOCK TABLES `service_combo_items` WRITE;
/*!40000 ALTER TABLE `service_combo_items` DISABLE KEYS */;
INSERT INTO `service_combo_items` VALUES (6,1,NULL,1,3,30),(7,1,NULL,2,3,29),(8,1,NULL,1,4,30),(9,1,NULL,2,4,31),(10,1,NULL,3,4,29),(11,1,NULL,1,5,12),(12,1,NULL,2,5,56);
/*!40000 ALTER TABLE `service_combo_items` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `service_combos`
--

DROP TABLE IF EXISTS `service_combos`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `service_combos` (
  `combo_id` bigint NOT NULL AUTO_INCREMENT,
  `combo_code` varchar(40) NOT NULL,
  `combo_name` varchar(200) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `created_by` bigint DEFAULT NULL,
  `description` varchar(500) DEFAULT NULL,
  `status` varchar(20) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `combo_price` decimal(15,2) DEFAULT NULL,
  `is_bookable_online` bit(1) NOT NULL DEFAULT b'0',
  PRIMARY KEY (`combo_id`),
  UNIQUE KEY `uk_service_combo_code` (`combo_code`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `service_combos`
--

LOCK TABLES `service_combos` WRITE;
/*!40000 ALTER TABLE `service_combos` DISABLE KEYS */;
INSERT INTO `service_combos` VALUES (3,'CB-NR-01','Combo Niềng răng 1','2026-11-22 11:09:40.951237',4,NULL,'ACTIVE','2026-11-22 11:09:40.951237',NULL,_binary '\0'),(4,'CB-NR-02','Combo Niềng răng 2 nhổ răng khôn','2026-11-22 11:10:28.321030',4,NULL,'ACTIVE','2026-11-22 11:10:28.321030',NULL,_binary '\0'),(5,'CB-03','Combo Nhổ Răng Vĩnh Viễn','2026-11-25 22:43:15.480665',4,NULL,'ACTIVE','2026-11-25 22:43:15.480665',NULL,_binary '\0');
/*!40000 ALTER TABLE `service_combos` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `service_commissions`
--

DROP TABLE IF EXISTS `service_commissions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `service_commissions` (
  `commission_id` bigint NOT NULL AUTO_INCREMENT,
  `performed_id` bigint NOT NULL,
  `staff_id` bigint NOT NULL,
  `role_type` enum('ASSISTANT','MAIN_DOCTOR') NOT NULL,
  `commission_amount` decimal(15,2) NOT NULL,
  `status` enum('APPROVED','PAID','PENDING') NOT NULL,
  `calculated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `payroll_item_id` bigint DEFAULT NULL,
  PRIMARY KEY (`commission_id`),
  UNIQUE KEY `uk_sc` (`performed_id`,`staff_id`,`role_type`),
  KEY `fk_sc_staff` (`staff_id`),
  KEY `FK55dfostxv062882rjmgjcoq5m` (`payroll_item_id`),
  CONSTRAINT `FK55dfostxv062882rjmgjcoq5m` FOREIGN KEY (`payroll_item_id`) REFERENCES `payroll_items` (`item_id`),
  CONSTRAINT `fk_sc_ps` FOREIGN KEY (`performed_id`) REFERENCES `performed_services` (`performed_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_sc_staff` FOREIGN KEY (`staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=39 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Hoa hồng kỹ thuật theo dịch vụ thực tế';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `service_commissions`
--

LOCK TABLES `service_commissions` WRITE;
/*!40000 ALTER TABLE `service_commissions` DISABLE KEYS */;
INSERT INTO `service_commissions` VALUES (1,70,9,'MAIN_DOCTOR',375000.00,'PENDING','2026-11-12 19:34:05',NULL),(2,86,16,'MAIN_DOCTOR',500.00,'PENDING','2026-11-22 09:29:01',NULL),(3,87,16,'MAIN_DOCTOR',225000.00,'PENDING','2026-11-22 09:50:23',NULL),(4,88,16,'MAIN_DOCTOR',25000.00,'PENDING','2026-11-22 10:07:42',NULL),(5,89,16,'MAIN_DOCTOR',2500.00,'PENDING','2026-11-22 10:08:19',NULL),(6,90,16,'MAIN_DOCTOR',25000.00,'PENDING','2026-11-22 10:08:25',NULL),(7,91,17,'MAIN_DOCTOR',25000.00,'PENDING','2026-11-22 11:12:11',NULL),(8,92,17,'MAIN_DOCTOR',2500.00,'PENDING','2026-11-22 11:12:25',NULL),(9,93,17,'MAIN_DOCTOR',25000.00,'PENDING','2026-11-22 11:12:29',NULL),(10,94,17,'MAIN_DOCTOR',5000.00,'PENDING','2026-11-22 07:57:41',NULL),(11,95,17,'MAIN_DOCTOR',5000.00,'PENDING','2026-11-22 07:42:41',NULL),(12,96,18,'MAIN_DOCTOR',5000.00,'PENDING','2026-11-22 07:52:41',NULL),(13,97,16,'MAIN_DOCTOR',25000.00,'PENDING','2026-11-22 14:03:26',NULL),(14,98,16,'MAIN_DOCTOR',2500.00,'PENDING','2026-11-22 14:04:11',NULL),(15,99,16,'MAIN_DOCTOR',25000.00,'PENDING','2026-11-22 14:04:28',NULL),(16,100,16,'MAIN_DOCTOR',25000.00,'PENDING','2026-11-22 14:18:49',NULL),(17,101,16,'MAIN_DOCTOR',2500.00,'PENDING','2026-11-22 14:19:22',NULL),(18,102,16,'MAIN_DOCTOR',25000.00,'PENDING','2026-11-22 14:19:27',NULL),(20,104,8,'MAIN_DOCTOR',5000.00,'PENDING','2026-11-25 22:57:15',NULL),(21,105,8,'MAIN_DOCTOR',5000.00,'PENDING','2026-11-25 23:00:00',NULL),(22,106,8,'MAIN_DOCTOR',2500.00,'PENDING','2026-11-25 23:00:08',NULL),(23,107,8,'MAIN_DOCTOR',5000.00,'PENDING','2026-11-25 23:00:13',NULL),(24,108,24,'MAIN_DOCTOR',7500.00,'PENDING','2026-11-28 16:29:26',NULL),(25,109,24,'MAIN_DOCTOR',15000.00,'PENDING','2026-11-28 16:29:26',NULL),(26,110,24,'MAIN_DOCTOR',22500.00,'PENDING','2026-11-28 16:29:26',NULL),(27,111,24,'MAIN_DOCTOR',7500.00,'PENDING','2026-11-28 16:29:26',NULL),(28,112,24,'MAIN_DOCTOR',20000.00,'PENDING','2026-11-28 16:29:26',NULL),(29,113,24,'MAIN_DOCTOR',5000.00,'PENDING','2026-11-28 16:29:26',NULL),(30,114,25,'MAIN_DOCTOR',7500.00,'PENDING','2026-11-28 16:30:39',NULL),(31,115,25,'MAIN_DOCTOR',22500.00,'PENDING','2026-11-28 16:30:39',NULL),(32,116,26,'MAIN_DOCTOR',7500.00,'PENDING','2026-11-28 16:30:39',NULL),(33,117,26,'MAIN_DOCTOR',15000.00,'PENDING','2026-11-28 16:30:39',NULL),(34,118,27,'MAIN_DOCTOR',7500.00,'PENDING','2026-11-28 16:30:40',NULL),(35,119,27,'MAIN_DOCTOR',90000.00,'PENDING','2026-11-28 16:30:40',NULL),(36,120,27,'MAIN_DOCTOR',22500.00,'PENDING','2026-11-28 16:30:40',NULL),(38,121,8,'MAIN_DOCTOR',2500.00,'PENDING','2026-11-28 17:45:55',NULL);
/*!40000 ALTER TABLE `service_commissions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `service_resource_requirements`
--

DROP TABLE IF EXISTS `service_resource_requirements`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `service_resource_requirements` (
  `requirement_id` bigint NOT NULL AUTO_INCREMENT,
  `equipment_type` enum('CONE_BEAM','IMPLANT_MOTOR','LASER','OTHER','SCANNER','XRAY') DEFAULT NULL,
  `is_required` bit(1) NOT NULL,
  `resource_kind` enum('EQUIPMENT_TYPE','ROOM_TYPE','SPECIFIC_EQUIPMENT','SPECIFIC_ROOM') NOT NULL,
  `room_type` enum('EXAM','LAB','OTHER','TREATMENT','XRAY') DEFAULT NULL,
  `usage_phase` enum('ALL','PREP','PROCEDURE','TURNOVER') NOT NULL,
  `equipment_id` bigint DEFAULT NULL,
  `room_id` bigint DEFAULT NULL,
  `service_id` bigint NOT NULL,
  PRIMARY KEY (`requirement_id`),
  KEY `idx_svc_res_req_service` (`service_id`,`resource_kind`),
  KEY `FK618siqkfa1hej5cdn72gqwgqk` (`equipment_id`),
  KEY `FK8e669rtm450ho2xgtf4wonf0v` (`room_id`),
  CONSTRAINT `FK618siqkfa1hej5cdn72gqwgqk` FOREIGN KEY (`equipment_id`) REFERENCES `clinic_equipments` (`equipment_id`),
  CONSTRAINT `FK8e669rtm450ho2xgtf4wonf0v` FOREIGN KEY (`room_id`) REFERENCES `rooms` (`room_id`),
  CONSTRAINT `FKh0jmqwmwqkglc68fqux1llvyy` FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `service_resource_requirements`
--

LOCK TABLES `service_resource_requirements` WRITE;
/*!40000 ALTER TABLE `service_resource_requirements` DISABLE KEYS */;
/*!40000 ALTER TABLE `service_resource_requirements` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `service_reviews`
--

DROP TABLE IF EXISTS `service_reviews`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `service_reviews` (
  `review_id` bigint NOT NULL AUTO_INCREMENT,
  `visit_id` bigint NOT NULL,
  `profile_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `rating` int NOT NULL,
  `comment` text,
  `tags` varchar(255) DEFAULT NULL,
  `clinic_response` text,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`review_id`),
  UNIQUE KEY `uk_review_visit` (`visit_id`),
  KEY `fk_sr_profile` (`profile_id`),
  KEY `fk_service_reviews_branch` (`branch_id`),
  CONSTRAINT `fk_service_reviews_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_sr_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_sr_visit` FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `service_reviews`
--

LOCK TABLES `service_reviews` WRITE;
/*!40000 ALTER TABLE `service_reviews` DISABLE KEYS */;
INSERT INTO `service_reviews` VALUES (1,23,16,1,5,'Bác sĩ làm nhẹ tay, nhân viên lễ tân tiếp đón rất chu đáo!','Tận tâm, Sạch sẽ, Nhanh chóng','Cảm ơn anh Bảo đã tin tưởng Nha khoa Cường Việt!','2026-11-12 19:34:06');
/*!40000 ALTER TABLE `service_reviews` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `services`
--

DROP TABLE IF EXISTS `services`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `services` (
  `service_id` bigint NOT NULL AUTO_INCREMENT,
  `category_id` bigint NOT NULL,
  `service_code` varchar(30) NOT NULL,
  `service_name` varchar(200) NOT NULL,
  `service_type` enum('CONSULTATION','LAB','PROCEDURE','PRODUCT','XRAY') NOT NULL,
  `unit` varchar(30) NOT NULL DEFAULT 'Lần',
  `base_price` decimal(15,2) NOT NULL DEFAULT '0.00',
  `surcharge_amount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `requires_tooth` tinyint(1) NOT NULL DEFAULT '0' COMMENT 'Bắt buộc chọn vị trí răng (FDI)',
  `is_paraclinical` tinyint(1) NOT NULL DEFAULT '0' COMMENT 'Dịch vụ chụp chiếu X-quang/XN',
  `result_template_json` json DEFAULT NULL COMMENT 'Cấu hình thông số kết quả chuẩn cho XN/X-quang (SCR-02.3)',
  `technical_requirements` text COMMENT 'Yêu cầu thực hiện kỹ thuật làm cơ sở thiết lập quy trình khám (UC-11)',
  `is_bookable_online` tinyint(1) NOT NULL DEFAULT '0',
  `warranty_months` int DEFAULT NULL,
  `description` text,
  `status` enum('ACTIVE','INACTIVE') NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `image_url` varchar(500) DEFAULT NULL,
  `estimated_duration_minutes` int NOT NULL,
  `doctor_required_in_prep` bit(1) NOT NULL,
  `doctor_required_in_turnover` bit(1) NOT NULL,
  `is_default_consultation` bit(1) NOT NULL,
  `is_room_exclusive` bit(1) NOT NULL,
  `preparation_duration_minutes` int NOT NULL,
  `procedure_duration_minutes` int NOT NULL,
  `requires_chair` bit(1) NOT NULL,
  `turnover_duration_minutes` int NOT NULL,
  `allow_same_visit` tinyint(1) DEFAULT '1',
  PRIMARY KEY (`service_id`),
  UNIQUE KEY `uk_service_code` (`service_code`),
  KEY `fk_svc_category` (`category_id`),
  CONSTRAINT `fk_svc_category` FOREIGN KEY (`category_id`) REFERENCES `service_categories` (`category_id`) ON DELETE RESTRICT
) ENGINE=InnoDB AUTO_INCREMENT=95 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Danh mục thủ thuật, xét nghiệm, X-quang';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `services`
--

LOCK TABLES `services` WRITE;
/*!40000 ALTER TABLE `services` DISABLE KEYS */;
INSERT INTO `services` VALUES (5,6,'TESTTEST1','testtest1','LAB','Lần',10000.00,0.00,0,1,'{\"parameters\": [{\"key\": \"ket_luan\", \"type\": \"TEXT\", \"unit\": \"\", \"label\": \"Kết luận\", \"required\": true, \"referenceRange\": \"\"}, {\"key\": \"so_anh\", \"type\": \"TEXT\", \"unit\": \"ảnh\", \"label\": \"Số ảnh\", \"required\": false, \"referenceRange\": \"\"}]}',NULL,1,NULL,NULL,'ACTIVE','2026-10-22 10:43:15',NULL,0,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(6,7,'DV-FT21-DEMO','Dịch vụ kiểm thử hóa đơn','PROCEDURE','Lần',500000.00,0.00,0,0,NULL,NULL,0,NULL,NULL,'ACTIVE','2026-10-24 17:17:58',NULL,0,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(7,8,'CLS-XQ-CHOP','Chụp X-quang quanh chóp (Periapical)','XRAY','Phim',50000.00,0.00,1,1,NULL,NULL,0,NULL,NULL,'ACTIVE','2026-10-24 13:40:55',NULL,0,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(8,8,'CLS-PANO','Chụp Panorama toàn cảnh (Toàn hàm)','XRAY','Phim',150000.00,0.00,0,1,NULL,NULL,0,NULL,NULL,'ACTIVE','2026-10-24 13:40:55',NULL,0,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(9,8,'CLS-CT-3D','Chụp CT ConeBeam 3D khảo sát xương','XRAY','Lần',500000.00,0.00,0,1,NULL,NULL,0,NULL,NULL,'ACTIVE','2026-10-24 13:40:55',NULL,0,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(10,8,'CLS-XN-MAU','Xét nghiệm máu đông (PT/APTT/INR)','LAB','Lần',200000.00,0.00,0,1,NULL,NULL,0,NULL,NULL,'ACTIVE','2026-10-24 13:40:55',NULL,0,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(11,8,'CLS-CEPHALO','Chụp Cephalometric sọ nghiêng','XRAY','Phim',200000.00,0.00,0,1,'{\"parameters\": [{\"key\": \"goc_sna\", \"type\": \"NUMBER\", \"unit\": \"độ\", \"label\": \"Góc SNA (đánh giá xương hàm trên)\", \"required\": true, \"referenceRange\": \"80 - 84\"}, {\"key\": \"ket_luan\", \"type\": \"TEXT\", \"unit\": \"\", \"label\": \"Kết luận\", \"required\": true, \"referenceRange\": \"\"}]}','\"Tháo bỏ kính mắt, khuyên tai, trang sức kim loại vùng đầu cổ trước khi chụp; phụ nữ nghi ngờ mang thai cần báo trước cho bác sĩ.\"',0,NULL,NULL,'ACTIVE','2026-10-24 13:40:55',NULL,0,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(12,4,'MA_CAOVOI','cạo vôi răng1','PROCEDURE','Lần',150000.00,0.00,0,0,NULL,NULL,1,NULL,'<p>lam sạch răng</p>','ACTIVE','2026-10-24 13:50:02',NULL,15,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(13,7,'TEST99','test99','PROCEDURE','Lần',10000.00,0.00,0,0,NULL,NULL,0,NULL,'123','ACTIVE','2026-10-28 14:47:12',NULL,0,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(14,9,'DV-KHAM-TQ','Khám & Tư vấn tổng quát','CONSULTATION','Lượt',150000.00,0.00,0,0,NULL,NULL,1,NULL,'Khám tổng quát sức khỏe răng miệng và tư vấn phác đồ.','ACTIVE','2026-11-12 19:34:05',NULL,20,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(15,9,'DV-CAOVOI','Lấy cao răng & Đánh bóng siêu âm','PROCEDURE','Hàm',300000.00,0.00,0,0,NULL,NULL,1,NULL,'Làm sạch mảng bám vôi răng bằng sóng siêu âm êm ái.','ACTIVE','2026-11-12 19:34:05',NULL,30,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(16,10,'DV-XQ-QUANH','Chụp X-quang quanh chóp kỹ thuật số','XRAY','Phim',100000.00,0.00,1,1,NULL,NULL,1,NULL,'Chụp phim X-quang kỹ thuật số khảo sát chân răng.','ACTIVE','2026-11-12 19:34:05',NULL,15,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(17,11,'DV-TRAM-COMP','Trám răng thẩm mỹ Composite 3M','PROCEDURE','Răng',450000.00,0.00,1,0,NULL,NULL,1,12,'Phục hồi thân răng sâu bằng vật liệu Composite 3M.','ACTIVE','2026-11-12 19:34:05',NULL,30,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(18,11,'DV-NOINHA-RHAM','Điều trị tủy răng hàm (Nội nha)','PROCEDURE','Răng',1800000.00,0.00,1,0,NULL,NULL,0,24,'<p>Làm sạch và hàn kín hệ thống ống tủy răng hàm.</p>','ACTIVE','2026-11-12 19:34:05',NULL,45,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(19,12,'DV-NHO-RKHON','Tiểu phẫu nhổ răng khôn mọc lệch Piezotome','PROCEDURE','Răng',2500000.00,0.00,1,0,NULL,NULL,1,NULL,'Nhổ răng khôn không sang chấn bằng máy siêu âm Piezotome.','ACTIVE','2026-11-12 19:34:05',NULL,45,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(20,13,'DV-SU-ZIRCO','Bọc răng sứ Zirconia cao cấp','PROCEDURE','Răng',4500000.00,500000.00,1,0,NULL,NULL,1,60,'<p>Phục hình mão răng toàn sứ Zirconia thẩm mỹ cao.</p>','ACTIVE','2026-11-12 19:34:05',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(21,14,'DV-NIENG-KL','Niềng răng mắc cài kim loại tự buộc','PROCEDURE','Liệu trình',32000000.00,0.00,0,0,NULL,NULL,1,36,'Chỉnh nha toàn hàm với mắc cài tự buộc chuẩn quốc tế.','ACTIVE','2026-11-12 19:34:05',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(29,14,'CHINH_NHA','chỉnh nha','PROCEDURE','Lần',25000000.00,0.00,1,0,NULL,NULL,1,NULL,NULL,'ACTIVE','2026-11-14 11:53:45',NULL,75,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(30,9,'DV-XN-MAU','Lấy máu xét nghiệm tiền phẫu','PROCEDURE','Lần',350000.00,0.00,0,1,NULL,NULL,1,NULL,'Xét nghiệm công thức máu & đông máu cơ bản trước tiểu phẫu hoặc chỉnh nha.','ACTIVE','2026-11-22 08:14:24','/uploads/images/clinic_treatment.png',15,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(31,12,'DV-NHORANG8','nhổ răng khôn','PROCEDURE','Lần',300000.00,0.00,1,0,NULL,NULL,1,NULL,NULL,'ACTIVE','2026-11-22 11:08:09',NULL,30,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,0,_binary '\0',0,1),(32,9,'CV-LAYCAORANG','Lấy cao răng','PROCEDURE','Lần',100000.00,0.00,0,0,NULL,NULL,1,NULL,'Lấy cao răng làm sạch mảng bám theo bảng giá niêm yết Phòng khám RHM Cường Việt.','ACTIVE','2026-11-25 16:26:54',NULL,30,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,30,_binary '',0,1),(33,11,'CV-TUY-1CHAN','Điều trị tủy răng 01 chân','PROCEDURE','Lần',400000.00,0.00,1,0,NULL,NULL,1,NULL,'Điều trị nội nha làm sạch và trám bít ống tủy cho răng 01 chân.','ACTIVE','2026-11-25 16:26:54',NULL,45,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,45,_binary '',0,1),(34,11,'CV-TUY-NHIEUCHAN','Điều trị tủy răng nhiều chân','PROCEDURE','Lần',500000.00,0.00,1,0,NULL,NULL,1,NULL,'Điều trị nội nha làm sạch và trám bít hệ thống ống tủy cho răng nhiều chân.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(35,11,'CV-TUY-LAI','Điều trị tủy lại','PROCEDURE','Lần',700000.00,0.00,1,0,NULL,NULL,1,NULL,'Tháo bỏ vật liệu cũ, làm sạch lại hệ thống ống tủy và trám bít phục hồi.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(36,11,'CV-HANRANGSAU','Hàn răng sâu','PROCEDURE','Răng',100000.00,0.00,1,0,NULL,NULL,1,NULL,'Giá niêm yết: 100.000 - 200.000 đ/Răng tùy kích thước và mức độ sâu.','ACTIVE','2026-11-25 16:26:54',NULL,30,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,30,_binary '',0,1),(37,15,'CV-GANDA','Gắn đá','PROCEDURE','Răng',300000.00,0.00,1,0,NULL,NULL,1,NULL,'Giá niêm yết: 300.000 - 500.000 đ/Răng tùy loại đá thẩm mỹ.','ACTIVE','2026-11-25 16:26:54',NULL,20,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,20,_binary '',0,1),(38,15,'CV-TAYTRANG-PLASMA','Tẩy trắng răng có sử dụng đèn Plasma','PROCEDURE','Hàm',1500000.00,0.00,0,0,NULL,NULL,1,NULL,'Tẩy trắng răng hoạt hóa bằng đèn Plasma tại phòng khám.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(39,21,'CV-TE-TUY-SUA','Điều trị tủy răng sữa','PROCEDURE','Răng',300000.00,0.00,1,0,NULL,NULL,1,NULL,'Điều trị tủy bảo tồn răng sữa cho trẻ em.','ACTIVE','2026-11-25 16:26:54',NULL,30,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,30,_binary '',0,1),(40,21,'CV-TE-NHOSUA','Nhổ răng sữa','PROCEDURE','Răng',0.00,0.00,1,0,NULL,NULL,1,NULL,'Nhổ răng sữa đến tuổi thay cho trẻ em (miễn phí theo bảng giá phòng khám).','ACTIVE','2026-11-25 16:26:54',NULL,15,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,15,_binary '',0,1),(41,21,'CV-TE-NHOCHANSUA','Nhổ chân răng sữa','PROCEDURE','Răng',0.00,0.00,1,0,NULL,NULL,1,NULL,'Nhổ chân răng sữa còn sót cho trẻ em (miễn phí theo bảng giá phòng khám).','ACTIVE','2026-11-25 16:26:54',NULL,15,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,15,_binary '',0,1),(42,21,'CV-TE-HANRANG','Hàn răng sâu trẻ em (răng sữa)','PROCEDURE','Răng',50000.00,0.00,1,0,NULL,NULL,1,NULL,'Giá niêm yết: 50.000 - 100.000 đ/Răng tùy mức độ sâu răng sữa.','ACTIVE','2026-11-25 16:26:54',NULL,20,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,20,_binary '',0,1),(43,21,'CV-TE-CHICHAPXE','Chích Apxe lợi trẻ em','PROCEDURE','Răng',0.00,0.00,1,0,NULL,NULL,1,NULL,'Xử lý chích rạch dẫn lưu áp-xe lợi răng sữa trẻ em (miễn phí theo bảng giá phòng khám).','ACTIVE','2026-11-25 16:26:54',NULL,15,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,15,_binary '',0,1),(44,21,'CV-TE-GELFLUOR','Dự phòng sâu răng bằng Gel Fluor','PROCEDURE','Hàm',150000.00,0.00,0,0,NULL,NULL,1,NULL,'Bôi Gel Fluor tái khoáng men răng phòng ngừa sâu răng cho trẻ.','ACTIVE','2026-11-25 16:26:54',NULL,20,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,20,_binary '',0,1),(45,21,'CV-TE-CHUPKL','Chụp kim loại bảo tồn răng sữa','PROCEDURE','Răng',400000.00,0.00,1,0,NULL,NULL,1,NULL,'Phục hồi chụp kim loại chế tác sẵn bảo tồn thân răng sữa bị vỡ lớn.','ACTIVE','2026-11-25 16:26:54',NULL,30,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,30,_binary '',0,1),(46,22,'CV-HL-BPCUNG','Hàm giả tháo lắp bán phần nhựa cứng','PROCEDURE','Hàm',2500000.00,0.00,0,0,NULL,NULL,1,NULL,'Phục hình hàm giả tháo lắp bán phần nền nhựa cứng.','ACTIVE','2026-11-25 16:26:54',NULL,45,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,45,_binary '',0,1),(47,22,'CV-HL-TPCUNG','Hàm giả tháo lắp toàn phần nhựa cứng','PROCEDURE','Hàm',5000000.00,0.00,0,0,NULL,NULL,1,NULL,'Phục hình hàm giả tháo lắp toàn hàm nền nhựa cứng.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(48,22,'CV-HL-BPDEO','Hàm giả tháo lắp bán phần nền nhựa dẻo','PROCEDURE','Hàm',2500000.00,0.00,0,0,NULL,NULL,1,NULL,'Phục hình hàm giả tháo lắp bán phần nền nhựa dẻo thẩm mỹ.','ACTIVE','2026-11-25 16:26:54',NULL,45,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,45,_binary '',0,1),(49,22,'CV-HL-TPDEO','Hàm giả tháo lắp toàn phần nền nhựa dẻo','PROCEDURE','Hàm',5000000.00,0.00,0,0,NULL,NULL,1,NULL,'Phục hình hàm giả tháo lắp toàn hàm nền nhựa dẻo.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(50,22,'CV-HL-THEMRANG','Thêm răng cho hàm giả tháo lắp','PROCEDURE','Răng',500000.00,0.00,1,0,NULL,NULL,1,NULL,'Bổ sung thêm đơn vị răng vào nền hàm giả tháo lắp.','ACTIVE','2026-11-25 16:26:54',NULL,30,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,30,_binary '',0,1),(51,22,'CV-HL-THEMMOC','Thêm móc cho hàm giả tháo lắp','PROCEDURE','Răng',500000.00,0.00,1,0,NULL,NULL,1,NULL,'Bổ sung thêm móc giữ vào hàm giả tháo lắp.','ACTIVE','2026-11-25 16:26:54',NULL,30,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,30,_binary '',0,1),(52,12,'CV-PT-LACCHO','Phẫu thuật nhổ răng lạc chỗ','PROCEDURE','Răng',500000.00,0.00,1,0,NULL,NULL,1,NULL,'Phẫu thuật nhổ răng mọc lạc chỗ ra khỏi cung hàm.','ACTIVE','2026-11-25 16:26:54',NULL,45,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,45,_binary '',0,1),(53,12,'CV-PT-RANGNGAM','Phẫu thuật nhổ răng ngầm','PROCEDURE','Răng',500000.00,0.00,1,0,NULL,NULL,1,NULL,'Phẫu thuật bộc lộ và nhổ bỏ răng mọc ngầm trong xương.','ACTIVE','2026-11-25 16:26:54',NULL,45,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,45,_binary '',0,1),(54,12,'CV-PT-KHONTREN','Phẫu thuật nhổ răng khôn hàm trên','PROCEDURE','Răng',1000000.00,0.00,1,0,NULL,NULL,1,NULL,'Tiểu phẫu nhổ răng số 8 (răng khôn) hàm trên.','ACTIVE','2026-11-25 16:26:54',NULL,45,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,45,_binary '',0,1),(55,12,'CV-PT-KHONDUOI','Phẫu thuật nhổ răng khôn hàm dưới','PROCEDURE','Răng',2000000.00,0.00,1,0,NULL,NULL,1,NULL,'Tiểu phẫu nhổ răng số 8 (răng khôn) hàm dưới.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(56,12,'CV-PT-NHOVINHVIEN','Nhổ răng vĩnh viễn','PROCEDURE','Răng',300000.00,0.00,1,0,NULL,NULL,1,NULL,'Giá niêm yết: 300.000 - 500.000 đ/Răng tùy độ khó chân răng.','ACTIVE','2026-11-25 16:26:54',NULL,30,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,30,_binary '',0,1),(57,12,'CV-PT-VETTHUONGPM','Phẫu thuật điều trị vết thương phần mềm vùng hàm mặt không thiếu tổ chức','PROCEDURE','Lần',500000.00,0.00,0,0,NULL,NULL,1,NULL,'Xử lý khâu phục hồi vết thương phần mềm vùng hàm mặt không thiếu tổ chức.','ACTIVE','2026-11-25 16:26:54',NULL,45,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,45,_binary '',0,1),(58,12,'CV-PT-KHOPTDH','Nắn sai khớp thái dương hàm','PROCEDURE','Lần',500000.00,0.00,0,0,NULL,NULL,1,NULL,'Thủ thuật nắn chỉnh đưa khớp thái dương hàm về đúng vị trí giải phẫu.','ACTIVE','2026-11-25 16:26:54',NULL,30,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,30,_binary '',0,1),(59,12,'CV-PT-CATLOICHUM','Cắt lợi chùm','PROCEDURE','Lần',300000.00,0.00,1,0,NULL,NULL,1,NULL,'Tiểu phẫu cắt bỏ phần lợi trùm gây viêm quanh thân răng.','ACTIVE','2026-11-25 16:26:54',NULL,30,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,30,_binary '',0,1),(60,14,'CV-NC-THEP2HAM','Nắn chỉnh răng bằng mắc cài thép 02 hàm','PROCEDURE','Hàm',20000000.00,0.00,0,0,NULL,NULL,1,NULL,'Giá niêm yết: 20.000.000 - 30.000.000 đ / liệu trình nắn chỉnh mắc cài thép 02 hàm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(61,14,'CV-NC-SU2HAM','Nắn chỉnh răng bằng mắc cài sứ 02 hàm','PROCEDURE','Hàm',30000000.00,0.00,0,0,NULL,NULL,1,NULL,'Giá niêm yết: 30.000.000 - 40.000.000 đ / liệu trình nắn chỉnh mắc cài sứ 02 hàm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(62,14,'CV-NC-DUYTRI1HAM','Duy trì kết quả điều trị (nắn chỉnh cố định) 01 hàm','PROCEDURE','Hàm',1000000.00,0.00,0,0,NULL,NULL,1,NULL,'Hàm duy trì giữ ổn định kết quả sau tháo mắc cài chỉnh nha cố định (01 hàm).','ACTIVE','2026-11-25 16:26:54',NULL,30,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,30,_binary '',0,1),(63,13,'CV-PH-ORO-BLEACH','Orodent-Bleach Zirconia','PROCEDURE','Răng',14000000.00,0.00,1,0,NULL,NULL,1,228,'Phục hình cố định Orodent-Bleach Zirconia · Xuất xứ: ITALY · Bảo hành: 19 năm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(64,13,'CV-PH-ORO-BLEACH-FULL','Orodent-Bleach Zirconia full','PROCEDURE','Răng',15000000.00,0.00,1,0,NULL,NULL,1,228,'Phục hình cố định Orodent-Bleach Zirconia full · Xuất xứ: ITALY · Bảo hành: 19 năm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(65,13,'CV-PH-ORO-WMATT','Orodent-White Matt Zirconia','PROCEDURE','Răng',12000000.00,0.00,1,0,NULL,NULL,1,228,'Phục hình cố định Orodent-White Matt Zirconia · Xuất xứ: ITALY · Bảo hành: 19 năm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(66,13,'CV-PH-ORO-WMATT-FULL','Orodent-White Matt Zirconia full','PROCEDURE','Răng',13000000.00,0.00,1,0,NULL,NULL,1,228,'Phục hình cố định Orodent-White Matt Zirconia full · Xuất xứ: ITALY · Bảo hành: 19 năm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(67,13,'CV-PH-ORO-HT','Orodent-High Translucent Zirconia','PROCEDURE','Răng',10000000.00,0.00,1,0,NULL,NULL,1,228,'Phục hình cố định Orodent-High Translucent Zirconia · Xuất xứ: ITALY · Bảo hành: 19 năm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(68,13,'CV-PH-ORO-HT-FULL','Orodent-High Translucent Zirconia full','PROCEDURE','Răng',11000000.00,0.00,1,0,NULL,NULL,1,228,'Phục hình cố định Orodent-High Translucent Zirconia full · Xuất xứ: ITALY · Bảo hành: 19 năm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(69,13,'CV-PH-ORO-GOLD','Orodent-Gold Zirconia','PROCEDURE','Răng',10000000.00,0.00,1,0,NULL,NULL,1,228,'Phục hình cố định Orodent-Gold Zirconia · Xuất xứ: ITALY · Bảo hành: 19 năm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(70,13,'CV-PH-ORO-GOLD-FULL','Orodent-Gold Zirconia full','PROCEDURE','Răng',11000000.00,0.00,1,0,NULL,NULL,1,228,'Phục hình cố định Orodent-Gold Zirconia full · Xuất xứ: ITALY · Bảo hành: 19 năm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(71,13,'CV-PH-NACERA','Nacera','PROCEDURE','Răng',7000000.00,0.00,1,0,NULL,NULL,1,120,'Phục hình răng toàn sứ Nacera · Xuất xứ: ĐỨC · Bảo hành: 10 năm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(72,13,'CV-PH-NACERA-Q3','Nacera Q3','PROCEDURE','Răng',8000000.00,0.00,1,0,NULL,NULL,1,180,'Phục hình răng toàn sứ Nacera Q3 · Xuất xứ: ĐỨC · Bảo hành: 15 năm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(73,13,'CV-PH-LAVA-3M','Lava 3M','PROCEDURE','Răng',7000000.00,0.00,1,0,NULL,NULL,1,180,'Phục hình răng toàn sứ Lava 3M · Xuất xứ: MỸ · Bảo hành: 15 năm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(74,13,'CV-PH-WHITEPEAK','Whitepeak','PROCEDURE','Răng',0.00,0.00,1,0,NULL,NULL,1,120,'Phục hình răng toàn sứ Whitepeak · Xuất xứ: ĐỨC · Bảo hành: 10 năm (vui lòng cập nhật lại đơn giá niêm yết).','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(75,13,'CV-PH-ZIRCONIA','Zirconia','PROCEDURE','Răng',2500000.00,0.00,1,0,NULL,NULL,1,120,'Phục hình răng toàn sứ Zirconia · Xuất xứ: ĐỨC · Bảo hành: 10 năm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(76,13,'CV-PH-ZIRCONIA-FULL','Zirconia full','PROCEDURE','Răng',3000000.00,0.00,1,0,NULL,NULL,1,120,'Phục hình răng toàn sứ Zirconia full · Xuất xứ: ĐỨC · Bảo hành: 10 năm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(77,13,'CV-PH-KATANA','Katana','PROCEDURE','Răng',2500000.00,0.00,1,0,NULL,NULL,1,120,'Phục hình răng toàn sứ Katana · Xuất xứ: NHẬT · Bảo hành: 10 năm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(78,13,'CV-PH-KATANA-FULL','Katana full','PROCEDURE','Răng',3000000.00,0.00,1,0,NULL,NULL,1,120,'Phục hình răng toàn sứ Katana full · Xuất xứ: NHẬT · Bảo hành: 10 năm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(79,13,'CV-PH-HT-SMILE','HT Smile','PROCEDURE','Răng',5000000.00,0.00,1,0,NULL,NULL,1,120,'Phục hình răng toàn sứ HT Smile · Xuất xứ: ĐỨC · Bảo hành: 10 năm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(80,13,'CV-PH-CERCON','Cercon','PROCEDURE','Răng',5000000.00,0.00,1,0,NULL,NULL,1,84,'Phục hình răng toàn sứ Cercon · Xuất xứ: ĐỨC · Bảo hành: 7 năm.','ACTIVE','2026-11-25 16:26:54',NULL,60,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,60,_binary '',0,1),(81,13,'CV-PH-SU-CRCO','Sứ kim loại chrome colbalt','PROCEDURE','Răng',2000000.00,0.00,1,0,NULL,NULL,1,60,'Phục hình răng sứ kim loại Chrome Cobalt · Xuất xứ: ĐỨC · Bảo hành: 5 năm.','ACTIVE','2026-11-25 16:26:54',NULL,45,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,45,_binary '',0,1),(82,13,'CV-PH-SU-TITAN','Sứ kim loại Titan','PROCEDURE','Răng',1500000.00,0.00,1,0,NULL,NULL,1,60,'Phục hình răng sứ kim loại Titan · Xuất xứ: ĐỨC · Bảo hành: 5 năm.','ACTIVE','2026-11-25 16:26:54',NULL,45,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,45,_binary '',0,1),(83,13,'CV-PH-SU-THUONG','Sứ kim loại thường','PROCEDURE','Răng',800000.00,0.00,1,0,NULL,NULL,1,36,'Phục hình răng sứ kim loại thường · Xuất xứ: MỸ · Bảo hành: 3 năm.','ACTIVE','2026-11-25 16:26:54',NULL,45,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,45,_binary '',0,1),(84,13,'CV-PH-KL-TOANBO','Kim loại toàn bộ','PROCEDURE','Răng',500000.00,0.00,1,0,NULL,NULL,1,60,'Phục hình mão kim loại toàn bộ · Bảo hành: 5 năm.','ACTIVE','2026-11-25 16:26:54',NULL,45,_binary '\0',_binary '\0',_binary '\0',_binary '\0',0,45,_binary '',0,1);
/*!40000 ALTER TABLE `services` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `staff_branch_assignments`
--

DROP TABLE IF EXISTS `staff_branch_assignments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `staff_branch_assignments` (
  `assignment_id` bigint NOT NULL AUTO_INCREMENT,
  `staff_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `role_id` bigint NOT NULL,
  `is_primary` tinyint(1) NOT NULL DEFAULT '0',
  `start_date` date NOT NULL,
  `end_date` date DEFAULT NULL,
  `status` enum('ACTIVE','ENDED') NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`assignment_id`),
  UNIQUE KEY `uk_sba` (`staff_id`,`branch_id`,`role_id`,`start_date`),
  KEY `fk_sba_branch` (`branch_id`),
  KEY `fk_sba_role` (`role_id`),
  CONSTRAINT `fk_sba_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_sba_role` FOREIGN KEY (`role_id`) REFERENCES `roles` (`role_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_sba_staff` FOREIGN KEY (`staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=30 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Phân công chi nhánh và vai trò nhân sự';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `staff_branch_assignments`
--

LOCK TABLES `staff_branch_assignments` WRITE;
/*!40000 ALTER TABLE `staff_branch_assignments` DISABLE KEYS */;
INSERT INTO `staff_branch_assignments` VALUES (1,2,1,4,1,'2026-10-24',NULL,'ACTIVE','2026-10-24 15:04:41'),(2,4,1,3,1,'2026-09-28',NULL,'ACTIVE','2026-10-28 19:50:39'),(4,6,1,4,1,'2026-10-31',NULL,'ACTIVE','2026-10-31 13:24:54'),(5,7,1,4,1,'2026-01-05',NULL,'ACTIVE','2026-01-05 08:00:00'),(6,8,1,2,1,'2026-10-16',NULL,'ACTIVE','2026-11-02 19:41:17'),(7,9,1,2,1,'2025-01-01',NULL,'ACTIVE','2026-11-12 19:34:05'),(8,10,2,2,1,'2025-01-01',NULL,'ACTIVE','2026-11-12 19:34:05'),(9,11,1,3,1,'2025-01-01',NULL,'ACTIVE','2026-11-12 19:34:05'),(10,12,1,4,1,'2025-01-01',NULL,'ACTIVE','2026-11-12 19:34:05'),(14,8,498,2,0,'2026-11-13',NULL,'ACTIVE','2026-11-13 21:04:42'),(15,16,1,2,1,'2026-11-01',NULL,'ACTIVE','2026-11-20 09:16:44'),(16,16,498,2,0,'2026-11-20',NULL,'ACTIVE','2026-11-20 11:03:36'),(17,17,1,2,1,'2025-01-01',NULL,'ACTIVE','2026-11-22 08:14:24'),(18,18,1,2,1,'2025-01-01',NULL,'ACTIVE','2026-11-22 08:14:24'),(24,24,499,2,1,'2026-11-28',NULL,'ACTIVE','2026-11-28 16:25:32'),(25,25,499,2,1,'2026-11-28',NULL,'ACTIVE','2026-11-28 16:25:33'),(26,26,499,2,1,'2026-11-28',NULL,'ACTIVE','2026-11-28 16:25:33'),(27,27,499,2,1,'2026-11-28',NULL,'ACTIVE','2026-11-28 16:25:34'),(28,28,499,3,1,'2026-11-28',NULL,'ACTIVE','2026-11-28 16:25:34'),(29,29,499,4,1,'2026-11-28',NULL,'ACTIVE','2026-11-28 16:25:35');
/*!40000 ALTER TABLE `staff_branch_assignments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `staff_profiles`
--

DROP TABLE IF EXISTS `staff_profiles`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `staff_profiles` (
  `staff_id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint DEFAULT NULL COMMENT 'Tài khoản đăng nhập tương ứng',
  `staff_code` varchar(20) NOT NULL,
  `full_name` varchar(150) NOT NULL,
  `gender` enum('FEMALE','MALE','OTHER') DEFAULT NULL,
  `dob` date DEFAULT NULL,
  `phone_number` varchar(20) DEFAULT NULL,
  `email` varchar(100) DEFAULT NULL,
  `id_card_number` varchar(20) DEFAULT NULL COMMENT 'CCCD',
  `department` varchar(100) DEFAULT NULL COMMENT 'Bác sĩ, Điều dưỡng, Lễ tân, Kế toán...',
  `position_title` varchar(100) DEFAULT NULL,
  `specialty` varchar(150) DEFAULT NULL COMMENT 'Chuyên môn: Niềng răng, Implant, Răng thẩm mỹ...',
  `practice_license_no` varchar(50) DEFAULT NULL COMMENT 'Số chứng chỉ hành nghề Y khoa',
  `moh_doctor_code` varchar(50) DEFAULT NULL COMMENT 'Mã bác sĩ liên thông Cổng BYT',
  `base_salary` decimal(15,2) NOT NULL DEFAULT '0.00',
  `allowance_amount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `insurance_salary` decimal(15,2) NOT NULL DEFAULT '0.00',
  `bank_account_number` varchar(30) DEFAULT NULL,
  `bank_name` varchar(100) DEFAULT NULL,
  `hire_date` date DEFAULT NULL,
  `status` enum('ACTIVE','INACTIVE') NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `contract_type` varchar(30) NOT NULL,
  `dependent_count` int NOT NULL,
  `has_personal_deduction` bit(1) NOT NULL,
  `has_tax_commitment` bit(1) NOT NULL,
  `is_tax_resident` bit(1) NOT NULL,
  `tax_code` varchar(30) DEFAULT NULL,
  `insurance_effective_from` date DEFAULT NULL,
  `insurance_effective_to` date DEFAULT NULL,
  `insurance_employee_rate_override` decimal(5,2) DEFAULT NULL,
  `insurance_employer_rate_override` decimal(5,2) DEFAULT NULL,
  `insurance_exemption_reason` varchar(255) DEFAULT NULL,
  `insurance_participation_status` enum('EXEMPT','PARTICIPATING','UNVERIFIED') NOT NULL,
  PRIMARY KEY (`staff_id`),
  UNIQUE KEY `uk_staff_code` (`staff_code`),
  UNIQUE KEY `uk_staff_user` (`user_id`),
  CONSTRAINT `fk_staff_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=30 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Hồ sơ nhân viên & bác sĩ';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `staff_profiles`
--

LOCK TABLES `staff_profiles` WRITE;
/*!40000 ALTER TABLE `staff_profiles` DISABLE KEYS */;
INSERT INTO `staff_profiles` VALUES (1,1,'BS-MAU-01','Bác sĩ mẫu 1','MALE',NULL,NULL,NULL,NULL,NULL,NULL,'Nha khoa mẫu 1',NULL,NULL,0.00,0.00,0.00,NULL,NULL,NULL,'ACTIVE','2026-10-22 10:23:53','2026-10-22 10:23:53','COLLABORATOR',0,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,'EXEMPT'),(2,6,'KT001','Huy','MALE',NULL,'0222222222','ketoan@gmail.com',NULL,'Kế toán','Nhân viên kế toán',NULL,NULL,NULL,6000000.00,0.00,0.00,NULL,NULL,NULL,'ACTIVE','2026-10-24 14:56:38','2026-11-01 18:28:35','COLLABORATOR',0,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,'EXEMPT'),(3,4,'admin1','admin1','MALE',NULL,NULL,NULL,NULL,'quản lý','quản trị viên',NULL,NULL,NULL,0.00,0.00,0.00,NULL,NULL,NULL,'ACTIVE','2026-10-26 16:26:16','2026-10-26 16:26:16','COLLABORATOR',0,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,'EXEMPT'),(4,161,'LTFT07','Lễ tân FT07',NULL,NULL,'0907700007','reception.ft07@dentalclinic.test',NULL,'Tiếp đón','Lễ tân',NULL,NULL,NULL,5000000.00,0.00,0.00,NULL,NULL,NULL,'ACTIVE','2026-10-28 19:50:39','2026-11-01 18:28:14','COLLABORATOR',0,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,'EXEMPT'),(6,NULL,'DEMO-P-1-2027','Nhân viên DEMO FT32 - 2027',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,8000000.00,0.00,0.00,NULL,NULL,'2026-10-31','ACTIVE','2026-10-31 13:24:54','2026-10-31 13:24:54','COLLABORATOR',0,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,'EXEMPT'),(7,NULL,'D26B1-NV','Nguyễn Minh An (DEMO tài chính)',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,9000000.00,0.00,0.00,NULL,NULL,'2026-01-05','ACTIVE','2026-01-05 08:00:00','2026-11-01 18:28:49','COLLABORATOR',0,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,'EXEMPT'),(8,7,'BS0007','bác sĩ huytest1','MALE','2003-11-06','0333333333','doctorhuytest1@gmail.com','012004001234',NULL,NULL,NULL,'bác sĩ lâm sàng','123',10000000.00,0.00,0.00,NULL,NULL,'2026-10-16','ACTIVE','2026-11-02 19:41:17','2026-11-02 19:41:17','COLLABORATOR',0,_binary '\0',_binary '\0',_binary '\0',NULL,NULL,NULL,NULL,NULL,NULL,'EXEMPT'),(9,260,'BS-SEED-01','BS.CKI Trần Minh Hoàng','MALE','1986-04-15','0901000101','bs.hoang@dentalclinic.com',NULL,'Lâm sàng','Bác sĩ RHM','Tiểu phẫu & Nội nha','001234/BYT-CCHN',NULL,25000000.00,3000000.00,18000000.00,NULL,NULL,'2025-01-01','ACTIVE','2026-11-12 19:34:05','2026-11-12 19:34:05','FULL_CONTRACT',0,_binary '',_binary '\0',_binary '',NULL,NULL,NULL,NULL,NULL,NULL,'EXEMPT'),(10,261,'BS-SEED-02','BS. Đỗ Lan Hương','FEMALE','1990-09-22','0901000102','bs.huong@dentalclinic.com',NULL,'Lâm sàng','Bác sĩ RHM','Chỉnh nha & Thẩm mỹ','005678/BYT-CCHN',NULL,22000000.00,2500000.00,16000000.00,NULL,NULL,'2025-01-01','ACTIVE','2026-11-12 19:34:05','2026-11-12 19:34:05','FULL_CONTRACT',0,_binary '',_binary '\0',_binary '',NULL,NULL,NULL,NULL,NULL,NULL,'EXEMPT'),(11,262,'LT-SEED-01','Nguyễn Thị Mai Anh','FEMALE','1997-08-20','0901000201','letan01@dentalclinic.com',NULL,'Tiếp đón & CSKH','Lễ tân & CSKH','Tiếp đón bệnh nhân',NULL,NULL,10000000.00,1500000.00,9000000.00,NULL,NULL,'2025-01-01','ACTIVE','2026-11-12 19:34:05','2026-11-12 19:34:05','FULL_CONTRACT',0,_binary '',_binary '\0',_binary '',NULL,NULL,NULL,NULL,NULL,NULL,'EXEMPT'),(12,263,'KT-SEED-01','Phạm Thanh Thủy','FEMALE','1993-02-11','0901000301','ketoan01@dentalclinic.com',NULL,'Tài chính - Kế toán','Kế toán thu ngân','Kế toán nội bộ',NULL,NULL,14000000.00,2000000.00,12000000.00,NULL,NULL,'2025-01-01','ACTIVE','2026-11-12 19:34:05','2026-11-12 19:34:05','FULL_CONTRACT',0,_binary '',_binary '\0',_binary '',NULL,NULL,NULL,NULL,NULL,NULL,'EXEMPT'),(13,264,'KHO-SEED-01','Lê Mạnh Hùng','MALE','1994-11-05','0901000401','kho01@dentalclinic.com',NULL,'Kho vật tư','Thủ kho vật tư','Quản lý vật tư nha khoa',NULL,NULL,11000000.00,1200000.00,9500000.00,NULL,NULL,'2025-01-01','ACTIVE','2026-11-12 19:34:05','2026-11-12 19:34:05','FULL_CONTRACT',0,_binary '',_binary '\0',_binary '',NULL,NULL,NULL,NULL,NULL,NULL,'EXEMPT'),(16,269,'BS0013','bacsi_huy 2',NULL,NULL,'09777777777','doctor2@gmail.com',NULL,'khối nha khoa','bác sĩ điều trị','nha khoa','bác sĩ nha khoa',NULL,2000000.00,0.00,0.00,NULL,NULL,'2026-11-01','ACTIVE','2026-11-20 09:16:44','2026-11-20 09:16:44','FULL_CONTRACT',0,_binary '',_binary '\0',_binary '',NULL,NULL,NULL,NULL,NULL,NULL,'UNVERIFIED'),(17,270,'BS-DEMO-01','BS. Trần Minh Khoa','MALE','1988-05-10','0904221001','bs.khoa.demo@dentalclinic.com',NULL,'Lâm sàng','Bác sĩ Răng-Hàm-Mặt','Phục hình sứ & Tiểu phẫu','009101/BYT-CCHN',NULL,24000000.00,3000000.00,18000000.00,NULL,NULL,'2025-01-01','ACTIVE','2026-11-22 08:14:24','2026-11-22 08:14:24','FULL_CONTRACT',0,_binary '',_binary '\0',_binary '',NULL,NULL,NULL,NULL,NULL,NULL,'EXEMPT'),(18,271,'BS-DEMO-02','BS. Lê Ngọc Anh','FEMALE','1991-09-18','0904221002','bs.anh.demo@dentalclinic.com',NULL,'Lâm sàng','Bác sĩ Răng-Hàm-Mặt','Nội nha & Chỉnh nha','009102/BYT-CCHN',NULL,24000000.00,3000000.00,18000000.00,NULL,NULL,'2025-01-01','ACTIVE','2026-11-22 08:14:24','2026-11-22 08:14:24','FULL_CONTRACT',0,_binary '',_binary '\0',_binary '',NULL,NULL,NULL,NULL,NULL,NULL,'EXEMPT'),(24,281,'BS-CN04-01','BS.CKI Nguyễn Minh Khang','MALE','1987-03-14','0904000101','bs.khang.cn04@dentalclinic.com','001087040101','Lâm sàng','Bác sĩ RHM Tổng quát','Răng hàm mặt','004101/BYT-CCHN',NULL,26000000.00,3000000.00,0.00,NULL,NULL,'2026-11-28','ACTIVE','2026-11-28 16:25:32','2026-11-28 16:25:33','FULL_CONTRACT',0,_binary '',_binary '\0',_binary '',NULL,NULL,NULL,NULL,NULL,NULL,'UNVERIFIED'),(25,282,'BS-CN04-02','ThS.BS Phạm Thảo Vy','FEMALE','1990-07-22','0904000102','bs.vy.cn04@dentalclinic.com','001190040102','Lâm sàng','Bác sĩ Chỉnh nha','Chỉnh nha','004102/BYT-CCHN',NULL,25000000.00,3000000.00,0.00,NULL,NULL,'2026-11-28','ACTIVE','2026-11-28 16:25:33','2026-11-28 16:25:33','FULL_CONTRACT',0,_binary '',_binary '\0',_binary '',NULL,NULL,NULL,NULL,NULL,NULL,'UNVERIFIED'),(26,283,'BS-CN04-03','BS.CKII Lê Quang Dũng','MALE','1984-11-05','0904000103','bs.dung.cn04@dentalclinic.com','001084040103','Lâm sàng','Bác sĩ Cấy ghép Implant','Implant','004103/BYT-CCHN',NULL,30000000.00,4000000.00,0.00,NULL,NULL,'2026-11-28','ACTIVE','2026-11-28 16:25:33','2026-11-28 16:25:33','FULL_CONTRACT',0,_binary '',_binary '\0',_binary '',NULL,NULL,NULL,NULL,NULL,NULL,'UNVERIFIED'),(27,284,'BS-CN04-04','BS. Trần Ngọc Linh','FEMALE','1992-05-19','0904000104','bs.linh.cn04@dentalclinic.com','001192040104','Lâm sàng','Bác sĩ Nội nha','Nội nha','004104/BYT-CCHN',NULL,23000000.00,2500000.00,0.00,NULL,NULL,'2026-11-28','ACTIVE','2026-11-28 16:25:34','2026-11-28 16:25:34','FULL_CONTRACT',0,_binary '',_binary '\0',_binary '',NULL,NULL,NULL,NULL,NULL,NULL,'UNVERIFIED'),(28,285,'LT-CN04-01','Vũ Thị Quỳnh Trang','FEMALE','1997-09-12','0904000201','letan.cn04@dentalclinic.com','001197040201','Tiếp đón & CSKH','Lễ tân & CSKH',NULL,NULL,NULL,11000000.00,1500000.00,0.00,NULL,NULL,'2026-11-28','ACTIVE','2026-11-28 16:25:34','2026-11-28 16:25:34','FULL_CONTRACT',0,_binary '',_binary '\0',_binary '',NULL,NULL,NULL,NULL,NULL,NULL,'UNVERIFIED'),(29,286,'KT-CN04-01','Đặng Thị Hương Giang','FEMALE','1994-02-28','0904000301','ketoan.cn04@dentalclinic.com','001194040301','Tài chính - Kế toán','Kế toán thu ngân',NULL,NULL,NULL,14000000.00,2000000.00,0.00,NULL,NULL,'2026-11-28','ACTIVE','2026-11-28 16:25:35','2026-11-28 16:25:35','FULL_CONTRACT',0,_binary '',_binary '\0',_binary '',NULL,NULL,NULL,NULL,NULL,NULL,'UNVERIFIED');
/*!40000 ALTER TABLE `staff_profiles` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `staff_schedules`
--

DROP TABLE IF EXISTS `staff_schedules`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `staff_schedules` (
  `schedule_id` bigint NOT NULL AUTO_INCREMENT,
  `staff_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `shift_id` bigint NOT NULL,
  `work_date` date NOT NULL,
  `status` enum('CANCELLED','ON_LEAVE','SCHEDULED') NOT NULL,
  `note` varchar(255) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`schedule_id`),
  UNIQUE KEY `uk_staff_schedule` (`staff_id`,`work_date`,`shift_id`),
  KEY `idx_schedule_branch_date` (`branch_id`,`work_date`),
  KEY `fk_sch_shift` (`shift_id`),
  CONSTRAINT `fk_sch_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_sch_shift` FOREIGN KEY (`shift_id`) REFERENCES `work_shifts` (`shift_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_sch_staff` FOREIGN KEY (`staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=347 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `staff_schedules`
--

LOCK TABLES `staff_schedules` WRITE;
/*!40000 ALTER TABLE `staff_schedules` DISABLE KEYS */;
INSERT INTO `staff_schedules` VALUES (1,8,1,4,'2026-11-03','SCHEDULED',NULL,'2026-11-02 19:42:00'),(2,8,1,6,'2026-11-02','SCHEDULED',NULL,'2026-11-02 19:52:49'),(3,8,1,6,'2026-11-05','SCHEDULED',NULL,'2026-11-05 20:59:59'),(4,8,1,4,'2026-11-06','SCHEDULED',NULL,'2026-11-06 12:05:44'),(5,8,1,5,'2026-11-06','SCHEDULED',NULL,'2026-11-06 12:05:50'),(6,8,1,6,'2026-11-06','SCHEDULED',NULL,'2026-11-06 12:05:54'),(7,8,1,4,'2026-11-07','SCHEDULED',NULL,'2026-11-06 12:06:04'),(8,8,1,5,'2026-11-07','SCHEDULED',NULL,'2026-11-06 12:06:07'),(9,8,1,6,'2026-11-07','SCHEDULED',NULL,'2026-11-06 12:06:09'),(10,8,1,4,'2026-11-08','SCHEDULED',NULL,'2026-11-06 12:06:12'),(11,8,1,5,'2026-11-08','SCHEDULED',NULL,'2026-11-06 12:06:15'),(12,8,1,6,'2026-11-08','SCHEDULED',NULL,'2026-11-06 12:06:17'),(13,8,1,4,'2026-11-09','SCHEDULED',NULL,'2026-11-08 21:06:40'),(14,8,1,5,'2026-11-09','SCHEDULED',NULL,'2026-11-08 21:06:43'),(15,8,1,6,'2026-11-09','SCHEDULED',NULL,'2026-11-08 21:06:46'),(16,8,1,4,'2026-11-10','SCHEDULED',NULL,'2026-11-08 21:07:15'),(17,8,1,6,'2026-11-12','SCHEDULED',NULL,'2026-11-08 21:07:15'),(18,8,1,4,'2026-11-13','SCHEDULED',NULL,'2026-11-08 21:07:15'),(19,8,1,5,'2026-11-13','SCHEDULED',NULL,'2026-11-08 21:07:15'),(20,8,1,6,'2026-11-13','SCHEDULED',NULL,'2026-11-08 21:07:15'),(21,8,1,4,'2026-11-14','SCHEDULED',NULL,'2026-11-08 21:07:15'),(22,8,1,5,'2026-11-14','SCHEDULED',NULL,'2026-11-08 21:07:15'),(23,8,1,6,'2026-11-14','SCHEDULED',NULL,'2026-11-08 21:07:15'),(24,8,1,4,'2026-11-15','SCHEDULED',NULL,'2026-11-08 21:07:15'),(25,8,1,5,'2026-11-15','SCHEDULED',NULL,'2026-11-08 21:07:15'),(26,8,1,6,'2026-11-15','SCHEDULED',NULL,'2026-11-08 21:07:15'),(27,2,1,4,'2026-11-12','SCHEDULED','Ca làm việc mặc định trong tuần','2026-11-12 19:34:05'),(28,4,1,4,'2026-11-12','SCHEDULED','Ca làm việc mặc định trong tuần','2026-11-12 19:34:05'),(29,6,1,4,'2026-11-12','SCHEDULED','Ca làm việc mặc định trong tuần','2026-11-12 19:34:05'),(30,7,1,4,'2026-11-12','SCHEDULED','Ca làm việc mặc định trong tuần','2026-11-12 19:34:05'),(31,9,1,4,'2026-11-12','SCHEDULED','Ca làm việc mặc định trong tuần','2026-11-12 19:34:05'),(32,10,2,1,'2026-11-12','SCHEDULED','Ca làm việc mặc định trong tuần','2026-11-12 19:34:05'),(33,11,1,4,'2026-11-12','SCHEDULED','Ca làm việc mặc định trong tuần','2026-11-12 19:34:05'),(34,12,1,4,'2026-11-12','SCHEDULED','Ca làm việc mặc định trong tuần','2026-11-12 19:34:05'),(42,8,498,10,'2026-11-20','SCHEDULED',NULL,'2026-11-20 09:10:04'),(48,16,1,4,'2026-11-20','SCHEDULED',NULL,'2026-11-20 09:16:57'),(49,16,1,5,'2026-11-20','SCHEDULED',NULL,'2026-11-20 09:17:00'),(51,8,1,5,'2026-11-20','SCHEDULED',NULL,'2026-11-20 13:59:10'),(54,16,1,5,'2026-11-21','SCHEDULED',NULL,'2026-11-21 15:14:29'),(55,16,1,6,'2026-11-21','SCHEDULED',NULL,'2026-11-21 15:14:33'),(56,8,1,5,'2026-11-21','SCHEDULED',NULL,'2026-11-21 15:14:35'),(57,8,1,6,'2026-11-21','SCHEDULED',NULL,'2026-11-21 15:14:38'),(58,16,1,4,'2026-11-22','SCHEDULED',NULL,'2026-11-22 08:10:44'),(59,16,1,5,'2026-11-22','SCHEDULED',NULL,'2026-11-22 08:10:47'),(60,8,1,5,'2026-11-22','SCHEDULED',NULL,'2026-11-22 08:10:50'),(61,8,1,6,'2026-11-22','SCHEDULED',NULL,'2026-11-22 08:10:53'),(62,16,498,12,'2026-11-28','SCHEDULED',NULL,'2026-11-25 14:53:35'),(64,18,1,6,'2026-11-25','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(65,17,1,6,'2026-11-25','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(66,16,1,6,'2026-11-25','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(67,9,1,6,'2026-11-25','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(68,8,1,6,'2026-11-25','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(69,18,1,4,'2026-11-25','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(70,17,1,4,'2026-11-25','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(71,16,1,4,'2026-11-25','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(72,9,1,4,'2026-11-25','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(73,8,1,4,'2026-11-25','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(74,18,1,5,'2026-11-25','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(75,17,1,5,'2026-11-25','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(76,16,1,5,'2026-11-25','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(77,9,1,5,'2026-11-25','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(78,8,1,5,'2026-11-25','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(94,18,1,6,'2026-11-26','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(95,17,1,6,'2026-11-26','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(96,16,1,6,'2026-11-26','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(97,9,1,6,'2026-11-26','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(98,8,1,6,'2026-11-26','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(99,18,1,4,'2026-11-26','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(100,17,1,4,'2026-11-26','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(101,16,1,4,'2026-11-26','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(102,9,1,4,'2026-11-26','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(103,8,1,4,'2026-11-26','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(104,18,1,5,'2026-11-26','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(105,17,1,5,'2026-11-26','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(106,16,1,5,'2026-11-26','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(107,9,1,5,'2026-11-26','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(108,8,1,5,'2026-11-26','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(124,18,1,6,'2026-11-27','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(125,17,1,6,'2026-11-27','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(126,16,1,6,'2026-11-27','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(127,9,1,6,'2026-11-27','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(128,8,1,6,'2026-11-27','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(129,18,1,4,'2026-11-27','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(130,17,1,4,'2026-11-27','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(131,16,1,4,'2026-11-27','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(132,9,1,4,'2026-11-27','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(133,8,1,4,'2026-11-27','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(134,18,1,5,'2026-11-27','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(135,17,1,5,'2026-11-27','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(136,16,1,5,'2026-11-27','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(137,9,1,5,'2026-11-27','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(138,8,1,5,'2026-11-27','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(154,18,1,6,'2026-11-28','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(155,17,1,6,'2026-11-28','CANCELLED','Datatest ca kham','2026-11-25 22:16:58'),(156,16,1,6,'2026-11-28','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(157,9,1,6,'2026-11-28','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(158,8,1,6,'2026-11-28','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(159,18,1,4,'2026-11-28','CANCELLED','Datatest ca kham','2026-11-25 22:16:58'),(160,17,1,4,'2026-11-28','CANCELLED','Datatest ca kham','2026-11-25 22:16:58'),(161,16,1,4,'2026-11-28','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(162,9,1,4,'2026-11-28','CANCELLED','Datatest ca kham','2026-11-25 22:16:58'),(163,8,1,4,'2026-11-28','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(164,18,1,5,'2026-11-28','CANCELLED','Datatest ca kham','2026-11-25 22:16:58'),(165,17,1,5,'2026-11-28','CANCELLED','Datatest ca kham','2026-11-25 22:16:58'),(166,16,1,5,'2026-11-28','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(167,9,1,5,'2026-11-28','CANCELLED','Datatest ca kham','2026-11-25 22:16:58'),(168,8,1,5,'2026-11-28','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(184,18,1,6,'2026-11-29','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(185,17,1,6,'2026-11-29','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(186,16,1,6,'2026-11-29','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(187,9,1,6,'2026-11-29','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(188,8,1,6,'2026-11-29','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(189,18,1,4,'2026-11-29','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(190,17,1,4,'2026-11-29','CANCELLED','Datatest ca kham','2026-11-25 22:16:58'),(191,16,1,4,'2026-11-29','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(192,9,1,4,'2026-11-29','CANCELLED','Datatest ca kham','2026-11-25 22:16:58'),(193,8,1,4,'2026-11-29','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(194,18,1,5,'2026-11-29','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(195,17,1,5,'2026-11-29','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(196,16,1,5,'2026-11-29','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(197,9,1,5,'2026-11-29','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(198,8,1,5,'2026-11-29','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(214,18,1,6,'2026-11-30','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(215,17,1,6,'2026-11-30','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(216,16,1,6,'2026-11-30','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(217,9,1,6,'2026-11-30','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(218,8,1,6,'2026-11-30','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(219,18,1,4,'2026-11-30','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(220,17,1,4,'2026-11-30','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(221,16,1,4,'2026-11-30','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(222,9,1,4,'2026-11-30','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(223,8,1,4,'2026-11-30','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(224,18,1,5,'2026-11-30','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(225,17,1,5,'2026-11-30','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(226,16,1,5,'2026-11-30','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(227,9,1,5,'2026-11-30','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(228,8,1,5,'2026-11-30','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(244,18,1,6,'2026-12-01','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(245,17,1,6,'2026-12-01','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(246,16,1,6,'2026-12-01','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(247,9,1,6,'2026-12-01','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(248,8,1,6,'2026-12-01','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(249,18,1,4,'2026-12-01','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(250,17,1,4,'2026-12-01','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(251,16,1,4,'2026-12-01','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(252,9,1,4,'2026-12-01','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(253,8,1,4,'2026-12-01','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(254,18,1,5,'2026-12-01','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(255,17,1,5,'2026-12-01','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(256,16,1,5,'2026-12-01','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(257,9,1,5,'2026-12-01','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(258,8,1,5,'2026-12-01','SCHEDULED','Datatest ca kham','2026-11-25 22:16:58'),(344,24,499,17,'2026-11-28','SCHEDULED',NULL,'2026-11-28 16:45:42'),(345,26,499,17,'2026-11-28','SCHEDULED',NULL,'2026-11-28 16:45:46'),(346,24,499,18,'2026-11-28','SCHEDULED',NULL,'2026-11-28 17:01:07');
/*!40000 ALTER TABLE `staff_schedules` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `stock_issue_items`
--

DROP TABLE IF EXISTS `stock_issue_items`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `stock_issue_items` (
  `issue_item_id` bigint NOT NULL AUTO_INCREMENT,
  `issue_id` bigint NOT NULL,
  `material_id` bigint NOT NULL,
  `batch_id` bigint DEFAULT NULL COMMENT 'Lô vật tư xuất (theo FEFO)',
  `quantity` decimal(12,3) NOT NULL,
  `notes` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`issue_item_id`),
  KEY `fk_sii_issue` (`issue_id`),
  KEY `fk_sii_mat` (`material_id`),
  KEY `fk_sii_batch` (`batch_id`),
  CONSTRAINT `fk_sii_batch` FOREIGN KEY (`batch_id`) REFERENCES `material_batches` (`batch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_sii_issue` FOREIGN KEY (`issue_id`) REFERENCES `stock_issues` (`issue_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_sii_mat` FOREIGN KEY (`material_id`) REFERENCES `materials` (`material_id`) ON DELETE RESTRICT
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Chi tiết vật tư trong phiếu xuất/điều chuyển/hủy kho';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `stock_issue_items`
--

LOCK TABLES `stock_issue_items` WRITE;
/*!40000 ALTER TABLE `stock_issue_items` DISABLE KEYS */;
INSERT INTO `stock_issue_items` VALUES (1,1,1023,1,4.000,'Xuất bán thuốc theo đơn DT8-FD550812 (Thuốc: Thuốc mô phỏng V8 FD550812 - Lô: LOT8-A-FD550812)'),(2,1,1023,2,6.000,'Xuất bán thuốc theo đơn DT8-FD550812 (Thuốc: Thuốc mô phỏng V8 FD550812 - Lô: LOT8-B-FD550812)'),(3,2,6,5,2.000,'Xuất dùng hàng ngày tại ghế khám');
/*!40000 ALTER TABLE `stock_issue_items` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `stock_issues`
--

DROP TABLE IF EXISTS `stock_issues`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `stock_issues` (
  `issue_id` bigint NOT NULL AUTO_INCREMENT,
  `issue_code` varchar(20) NOT NULL,
  `branch_id` bigint NOT NULL,
  `issue_type` enum('DISCARD_EXPIRED','INTERNAL_USE','OTHER','PRESCRIPTION_OUT','PRESCRIPTION_RETURN','TRANSFER') NOT NULL,
  `issue_date` date NOT NULL,
  `destination_branch_id` bigint DEFAULT NULL,
  `issuer_id` bigint NOT NULL,
  `notes` varchar(255) DEFAULT NULL,
  `signature_url` varchar(500) DEFAULT NULL,
  `signed_at` datetime(6) DEFAULT NULL,
  `signed_by_name` varchar(150) DEFAULT NULL,
  `signed_by_user_id` bigint DEFAULT NULL,
  `issue_reason` varchar(255) DEFAULT NULL,
  `prescription_code` varchar(30) DEFAULT NULL,
  `prescription_id` bigint DEFAULT NULL,
  PRIMARY KEY (`issue_id`),
  UNIQUE KEY `uk_si_code` (`issue_code`),
  KEY `fk_si_branch` (`branch_id`),
  KEY `fk_si_dest` (`destination_branch_id`),
  KEY `fk_si_issuer` (`issuer_id`),
  KEY `FKhbtmgm34x9k1jj6oobcewt60o` (`prescription_id`),
  CONSTRAINT `fk_si_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_si_dest` FOREIGN KEY (`destination_branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_si_issuer` FOREIGN KEY (`issuer_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT,
  CONSTRAINT `FKhbtmgm34x9k1jj6oobcewt60o` FOREIGN KEY (`prescription_id`) REFERENCES `prescriptions` (`prescription_id`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Phiếu xuất kho vật tư';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `stock_issues`
--

LOCK TABLES `stock_issues` WRITE;
/*!40000 ALTER TABLE `stock_issues` DISABLE KEYS */;
INSERT INTO `stock_issues` VALUES (1,'PX261028-217E8CDE',1,'INTERNAL_USE','2026-10-28',NULL,2,'Xuất bán thuốc theo Hóa đơn HDT20261028-C5FF93E9 - Đơn thuốc: DT8-FD550812',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(2,'PX-SEED-001',2,'INTERNAL_USE','2026-11-12',NULL,13,'Xuất vật tư tiêu hao cho phòng khám',NULL,NULL,NULL,NULL,NULL,NULL,NULL);
/*!40000 ALTER TABLE `stock_issues` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `stock_receipt_items`
--

DROP TABLE IF EXISTS `stock_receipt_items`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `stock_receipt_items` (
  `receipt_item_id` bigint NOT NULL AUTO_INCREMENT,
  `receipt_id` bigint NOT NULL,
  `material_id` bigint NOT NULL,
  `batch_number` varchar(50) NOT NULL,
  `expiry_date` date NOT NULL,
  `quantity` decimal(12,3) NOT NULL,
  `unit_price` decimal(15,2) NOT NULL,
  PRIMARY KEY (`receipt_item_id`),
  KEY `fk_sri_receipt` (`receipt_id`),
  KEY `fk_sri_mat` (`material_id`),
  CONSTRAINT `fk_sri_mat` FOREIGN KEY (`material_id`) REFERENCES `materials` (`material_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_sri_receipt` FOREIGN KEY (`receipt_id`) REFERENCES `stock_receipts` (`receipt_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `stock_receipt_items`
--

LOCK TABLES `stock_receipt_items` WRITE;
/*!40000 ALTER TABLE `stock_receipt_items` DISABLE KEYS */;
INSERT INTO `stock_receipt_items` VALUES (1,1,1,'LO-COMP-2026-01','2027-11-12',25.000,450000.00);
/*!40000 ALTER TABLE `stock_receipt_items` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `stock_receipts`
--

DROP TABLE IF EXISTS `stock_receipts`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `stock_receipts` (
  `receipt_id` bigint NOT NULL AUTO_INCREMENT,
  `receipt_code` varchar(20) NOT NULL,
  `branch_id` bigint NOT NULL,
  `supplier_id` bigint NOT NULL,
  `supplier_invoice_no` varchar(50) DEFAULT NULL COMMENT 'Số hóa đơn mua hàng NCC (SCR-27.3)',
  `receipt_date` date NOT NULL,
  `total_amount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `receiver_id` bigint NOT NULL,
  `notes` varchar(255) DEFAULT NULL,
  `attachment_url` varchar(500) DEFAULT NULL COMMENT 'Ảnh chụp/scan hóa đơn và chứng từ mua hàng để đối soát (FT27)',
  `signature_url` varchar(500) DEFAULT NULL,
  `signed_at` datetime(6) DEFAULT NULL,
  `signed_by_name` varchar(150) DEFAULT NULL,
  `signed_by_user_id` bigint DEFAULT NULL,
  PRIMARY KEY (`receipt_id`),
  UNIQUE KEY `uk_sr_code` (`receipt_code`),
  KEY `fk_sr_branch` (`branch_id`),
  KEY `fk_sr_supplier` (`supplier_id`),
  KEY `fk_sr_receiver` (`receiver_id`),
  CONSTRAINT `fk_sr_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_sr_receiver` FOREIGN KEY (`receiver_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_sr_supplier` FOREIGN KEY (`supplier_id`) REFERENCES `suppliers` (`supplier_id`) ON DELETE RESTRICT
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Phiếu nhập kho vật tư';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `stock_receipts`
--

LOCK TABLES `stock_receipts` WRITE;
/*!40000 ALTER TABLE `stock_receipts` DISABLE KEYS */;
INSERT INTO `stock_receipts` VALUES (1,'PN-SEED-001',2,1,'HD-3M-2026-01','2026-11-12',16750000.00,13,'Nhập lô vật tư nha khoa đầu kỳ',NULL,NULL,NULL,NULL,NULL);
/*!40000 ALTER TABLE `stock_receipts` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `supplier_payments`
--

DROP TABLE IF EXISTS `supplier_payments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `supplier_payments` (
  `supplier_payment_id` bigint NOT NULL AUTO_INCREMENT,
  `amount` decimal(15,2) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `notes` varchar(255) DEFAULT NULL,
  `payment_code` varchar(30) NOT NULL,
  `payment_date` date NOT NULL,
  `payment_method` varchar(30) NOT NULL,
  `reference_no` varchar(100) DEFAULT NULL,
  `branch_id` bigint NOT NULL,
  `paid_by` bigint NOT NULL,
  `receipt_id` bigint DEFAULT NULL,
  `supplier_id` bigint NOT NULL,
  `signature_url` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`supplier_payment_id`),
  UNIQUE KEY `uk_sp_payment_code` (`payment_code`),
  KEY `idx_sp_branch_supplier` (`branch_id`,`supplier_id`,`payment_date`),
  KEY `FKlcoxsoewa7abgehcyqvvql4no` (`paid_by`),
  KEY `FKqo9un6lg86gai4byn6cqwfn8a` (`receipt_id`),
  KEY `FKdwv3fhnvnbuvd6h2ri8iuiw2q` (`supplier_id`),
  CONSTRAINT `FK9cvhem38gru3m3bw3wfuvglyo` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`),
  CONSTRAINT `FKdwv3fhnvnbuvd6h2ri8iuiw2q` FOREIGN KEY (`supplier_id`) REFERENCES `suppliers` (`supplier_id`),
  CONSTRAINT `FKlcoxsoewa7abgehcyqvvql4no` FOREIGN KEY (`paid_by`) REFERENCES `staff_profiles` (`staff_id`),
  CONSTRAINT `FKqo9un6lg86gai4byn6cqwfn8a` FOREIGN KEY (`receipt_id`) REFERENCES `stock_receipts` (`receipt_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `supplier_payments`
--

LOCK TABLES `supplier_payments` WRITE;
/*!40000 ALTER TABLE `supplier_payments` DISABLE KEYS */;
INSERT INTO `supplier_payments` VALUES (1,10000000.00,'2026-11-12 19:34:05.000000','Thanh toán đợt 1 hóa đơn nhập kho 3M','PC-NCC-SEED-01','2026-11-12','BANK_TRANSFER','UNC-3M-001',2,12,1,1,NULL);
/*!40000 ALTER TABLE `supplier_payments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `suppliers`
--

DROP TABLE IF EXISTS `suppliers`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `suppliers` (
  `supplier_id` bigint NOT NULL AUTO_INCREMENT,
  `supplier_code` varchar(30) NOT NULL,
  `supplier_name` varchar(200) NOT NULL,
  `tax_code` varchar(20) DEFAULT NULL,
  `phone_number` varchar(20) DEFAULT NULL,
  `address` varchar(255) DEFAULT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`supplier_id`),
  UNIQUE KEY `uk_supp_code` (`supplier_code`)
) ENGINE=InnoDB AUTO_INCREMENT=605 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Nhà cung cấp vật tư y tế, xưởng Labo';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `suppliers`
--

LOCK TABLES `suppliers` WRITE;
/*!40000 ALTER TABLE `suppliers` DISABLE KEYS */;
INSERT INTO `suppliers` VALUES (1,'NCC-3M','Công ty Thiết bị Nha khoa 3M Việt Nam','0101234567','0901112233','Tầng 12, Quận 1, TP.HCM',1),(2,'NCC-SEPTODONT','Công ty Dược & Vật tư Nha khoa Septodont','0102345678','0902223344','88 Nguyễn Chí Thanh, Đống Đa, Hà Nội',1),(3,'NCC-DENTSPLY','Công ty Vật tư Nha khoa Dentsply Sirona','0103456789','0903334455','25 Lê Duẩn, Quận 1, TP.HCM',1),(318,'LB02','Labo Đức Phát',NULL,'02838003344','Quận Tân Bình, TP. Hồ Chí Minh',1),(319,'LB-XN','Trung tâm Xét nghiệm Y khoa Medlatec',NULL,'1900565656','Số 42 Nghĩa Dũng, Ba Đình, Hà Nội',1),(603,'NCC-LABO-AV','Xưởng Phục Hình Răng Sứ Labo An Việt','0109887766','0909887766','15 Hoàng Cầu, Đống Đa, Hà Nội',1),(604,'NCC-LABO-HD','Xưởng Labo Hải Đăng','0319887766','0909334455','210 Lý Tự Trọng, Quận 1, TP.HCM',1);
/*!40000 ALTER TABLE `suppliers` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `system_audit_logs`
--

DROP TABLE IF EXISTS `system_audit_logs`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `system_audit_logs` (
  `log_id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint DEFAULT NULL,
  `branch_id` bigint DEFAULT NULL,
  `action` varchar(50) NOT NULL,
  `entity_table` varchar(60) NOT NULL,
  `entity_id` bigint DEFAULT NULL,
  `old_values_json` json DEFAULT NULL,
  `new_values_json` json DEFAULT NULL,
  `ip_address` varchar(45) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`log_id`),
  KEY `idx_audit_table_id` (`entity_table`,`entity_id`),
  KEY `fk_audit_user` (`user_id`),
  KEY `fk_audit_branch` (`branch_id`),
  CONSTRAINT `fk_audit_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_audit_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=210 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Nhật ký kiểm toán bảo mật';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `system_audit_logs`
--

LOCK TABLES `system_audit_logs` WRITE;
/*!40000 ALTER TABLE `system_audit_logs` DISABLE KEYS */;
INSERT INTO `system_audit_logs` VALUES (1,5,1,'CREATE_DEPENDENT','patient_profiles',14,NULL,'{\"dob\": \"2018-11-23\", \"address\": \"hòa lạc\", \"branchId\": 1, \"fullName\": \"Huy Hoang Quang\", \"profileId\": 14, \"phoneNumber\": \"01111111111\", \"guardianName\": \"patient1\"}',NULL,'2026-10-29 10:22:28'),(2,4,1,'CHECK_IN_APPOINTMENT','visits',16,NULL,'{\"profileId\": 15, \"visitStatus\": \"WAITING\", \"appointmentId\": 18, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-06 18:41:12'),(3,7,1,'REOPEN_CLINICAL','visits',16,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-06 18:47:16'),(4,7,1,'REOPEN_CLINICAL','visits',16,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-06 18:48:38'),(5,7,1,'REOPEN_CLINICAL','visits',16,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-06 18:53:30'),(6,7,1,'REOPEN_CLINICAL','visits',16,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-06 18:55:37'),(7,7,1,'REOPEN_CLINICAL','visits',16,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-06 19:03:47'),(8,7,1,'REOPEN_CLINICAL','visits',16,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-06 19:14:18'),(9,4,1,'CHECK_IN_APPOINTMENT','visits',17,NULL,'{\"profileId\": 2, \"visitStatus\": \"WAITING\", \"appointmentId\": 19, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-06 19:56:00'),(10,7,1,'REOPEN_CLINICAL','visits',17,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-06 20:07:37'),(11,4,1,'CHECK_IN_APPOINTMENT','visits',18,NULL,'{\"profileId\": 15, \"visitStatus\": \"WAITING\", \"appointmentId\": 20, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-08 15:02:12'),(12,4,1,'ASSIGN_VISIT','visits',18,'{\"value\": \"doctor=,room=null,chair=null\"}','{\"value\": \"doctor=8,room=null,chair=null\"}',NULL,'2026-11-08 15:02:17'),(13,4,1,'ISSUE_EXAM_TICKET','visits',18,NULL,'{\"value\": \"01\"}',NULL,'2026-11-08 16:51:40'),(14,4,1,'QUEUE_CALL','queue_tickets',1,'{\"status\": \"WAITING\"}','{\"reason\": \"\", \"status\": \"CALLED\", \"priorityScore\": 0}',NULL,'2026-11-08 17:26:16'),(15,4,1,'CHECK_IN_APPOINTMENT','visits',19,NULL,'{\"priority\": false, \"emergency\": false, \"profileId\": 1, \"visitStatus\": \"WAITING\", \"appointmentId\": 23, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-08 20:43:18'),(16,7,1,'ISSUE_EXAM_TICKET','visits',19,NULL,'{\"value\": \"02\"}',NULL,'2026-11-08 20:43:43'),(17,161,1,'CONFIRM_AND_CHECK_IN','visits',20,NULL,'{\"priority\": false, \"emergency\": false, \"profileId\": 2, \"visitStatus\": \"WAITING\", \"appointmentId\": 21, \"appointmentStatusBefore\": \"PENDING\"}',NULL,'2026-11-08 22:07:40'),(18,161,1,'ASSIGN_VISIT','visits',20,'{\"value\": \"doctor=,room=null,chair=null\"}','{\"value\": \"doctor=8,room=null,chair=null\"}',NULL,'2026-11-08 22:09:13'),(19,161,1,'ISSUE_EXAM_TICKET','visits',20,NULL,'{\"value\": \"03\"}',NULL,'2026-11-08 22:09:13'),(20,7,1,'QUEUE_CALL','queue_tickets',1,'{\"status\": \"CALLED\"}','{\"reason\": \"\", \"status\": \"CALLED\", \"priorityScore\": 0}',NULL,'2026-11-08 22:09:28'),(21,7,1,'QUEUE_PAUSE','queue_tickets',1,'{\"status\": \"CALLED\"}','{\"reason\": \"Bác sĩ yêu cầu tạm dừng ca khám\", \"status\": \"PAUSED\", \"priorityScore\": 0}',NULL,'2026-11-08 22:12:34'),(22,7,1,'QUEUE_CALL','queue_tickets',2,'{\"status\": \"WAITING\"}','{\"reason\": \"\", \"status\": \"CALLED\", \"priorityScore\": 0}',NULL,'2026-11-08 22:12:36'),(23,161,1,'CHECK_IN_APPOINTMENT','visits',21,NULL,'{\"priority\": false, \"emergency\": false, \"profileId\": 14, \"visitStatus\": \"WAITING\", \"appointmentId\": 25, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-08 22:32:51'),(24,161,1,'ISSUE_EXAM_TICKET','visits',21,NULL,'{\"value\": \"04\"}',NULL,'2026-11-08 22:33:12'),(25,161,1,'CHECK_IN_APPOINTMENT','visits',22,NULL,'{\"priority\": false, \"emergency\": false, \"profileId\": 14, \"visitStatus\": \"WAITING\", \"appointmentId\": 26, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-09 14:46:27'),(26,7,1,'REOPEN_CLINICAL','visits',22,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-09 16:38:15'),(27,7,1,'REOPEN_CLINICAL','visits',22,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-09 22:44:40'),(28,7,1,'REOPEN_CLINICAL','visits',22,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-09 22:46:03'),(29,7,1,'REOPEN_CLINICAL','visits',22,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-09 22:49:08'),(30,7,1,'REOPEN_CLINICAL','visits',22,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-09 22:50:56'),(31,1,1,'SEED_INIT','branches',1,NULL,'{\"note\": \"Khởi tạo dữ liệu mẫu toàn hệ thống\"}','127.0.0.1','2026-11-12 19:34:06'),(32,4,498,'CHECK_IN_APPOINTMENT','visits',30,NULL,'{\"priority\": false, \"emergency\": false, \"profileId\": 14, \"visitStatus\": \"WAITING\", \"appointmentId\": 34, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-13 19:52:51'),(33,4,498,'ISSUE_EXAM_TICKET','visits',30,NULL,'{\"value\": \"01\"}',NULL,'2026-11-13 19:52:55'),(34,4,498,'QUEUE_CALL','queue_tickets',8,'{\"status\": \"WAITING\"}','{\"reason\": \"\", \"status\": \"CALLED\", \"priorityScore\": 0}',NULL,'2026-11-13 19:53:02'),(35,4,1,'CHECK_IN_APPOINTMENT','visits',31,NULL,'{\"priority\": false, \"emergency\": false, \"profileId\": 16, \"visitStatus\": \"WAITING\", \"appointmentId\": 30, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-13 19:59:16'),(36,4,1,'ISSUE_EXAM_TICKET','visits',31,NULL,'{\"value\": \"01\"}',NULL,'2026-11-13 19:59:21'),(37,4,1,'QUEUE_CALL','queue_tickets',9,'{\"status\": \"WAITING\"}','{\"reason\": \"\", \"status\": \"CALLED\", \"priorityScore\": 0}',NULL,'2026-11-13 19:59:25'),(38,4,1,'QUEUE_CALL','queue_tickets',9,'{\"status\": \"CALLED\"}','{\"reason\": \"\", \"status\": \"CALLED\", \"priorityScore\": 0}',NULL,'2026-11-13 19:59:28'),(39,4,1,'QUEUE_CALL','queue_tickets',9,'{\"status\": \"CALLED\"}','{\"reason\": \"\", \"status\": \"CALLED\", \"priorityScore\": 0}',NULL,'2026-11-13 19:59:29'),(40,4,1,'QUEUE_CALL','queue_tickets',9,'{\"status\": \"CALLED\"}','{\"reason\": \"\", \"status\": \"CALLED\", \"priorityScore\": 0}',NULL,'2026-11-13 19:59:30'),(41,4,1,'QUEUE_CALL','queue_tickets',9,'{\"status\": \"CALLED\"}','{\"reason\": \"\", \"status\": \"CALLED\", \"priorityScore\": 0}',NULL,'2026-11-13 19:59:31'),(42,4,1,'QUEUE_CALL','queue_tickets',9,'{\"status\": \"CALLED\"}','{\"reason\": \"\", \"status\": \"CALLED\", \"priorityScore\": 0}',NULL,'2026-11-13 19:59:32'),(43,4,1,'QUEUE_CALL','queue_tickets',9,'{\"status\": \"CALLED\"}','{\"reason\": \"\", \"status\": \"CALLED\", \"priorityScore\": 0}',NULL,'2026-11-13 19:59:32'),(44,4,498,'CHECK_IN_APPOINTMENT','visits',32,NULL,'{\"priority\": false, \"emergency\": false, \"profileId\": 2, \"visitStatus\": \"WAITING\", \"appointmentId\": 36, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-13 20:11:34'),(45,4,498,'QUEUE_CALL','queue_tickets',8,'{\"status\": \"CALLED\"}','{\"reason\": \"\", \"status\": \"CALLED\", \"priorityScore\": 0}',NULL,'2026-11-13 20:11:54'),(46,4,498,'ISSUE_EXAM_TICKET','visits',32,NULL,'{\"value\": \"02\"}',NULL,'2026-11-13 20:12:05'),(47,4,498,'QUEUE_EMERGENCY','queue_tickets',10,'{\"status\": \"WAITING\"}','{\"reason\": \"Ca cấp cứu đau răng cấp tính cần xử lý ngay\", \"status\": \"CALLED\", \"priorityScore\": 100}',NULL,'2026-11-13 20:14:20'),(48,4,498,'CHECK_IN_APPOINTMENT','visits',33,NULL,'{\"priority\": false, \"emergency\": false, \"profileId\": 15, \"visitStatus\": \"WAITING\", \"appointmentId\": 37, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-13 20:30:38'),(49,4,498,'ISSUE_EXAM_TICKET','visits',33,NULL,'{\"value\": \"02\"}',NULL,'2026-11-13 20:30:42'),(50,4,498,'QUEUE_PRIORITIZE','queue_tickets',11,'{\"status\": \"WAITING\"}','{\"reason\": \"Bệnh nhân cao tuổi (trên 65 tuổi) cần hỗ trợ\", \"status\": \"WAITING\", \"priorityScore\": 50}',NULL,'2026-11-13 21:06:26'),(51,4,1,'CONFIRM_AND_CHECK_IN','visits',34,NULL,'{\"priority\": false, \"emergency\": false, \"profileId\": 19, \"visitStatus\": \"WAITING\", \"appointmentId\": 42, \"appointmentStatusBefore\": \"PENDING\"}',NULL,'2026-11-14 11:33:54'),(52,4,1,'ISSUE_EXAM_TICKET','visits',34,NULL,'{\"value\": \"01\"}',NULL,'2026-11-14 11:34:01'),(53,7,1,'REOPEN_CLINICAL','visits',34,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-14 16:35:29'),(54,4,498,'CHECK_IN_APPOINTMENT','visits',35,NULL,'{\"priority\": false, \"emergency\": false, \"profileId\": 2, \"visitStatus\": \"WAITING\", \"appointmentId\": 43, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-14 16:39:47'),(55,4,1,'CHECK_IN_APPOINTMENT','visits',36,NULL,'{\"priority\": false, \"emergency\": false, \"profileId\": 14, \"visitStatus\": \"WAITING\", \"appointmentId\": 44, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-14 16:41:10'),(56,4,498,'ISSUE_EXAM_TICKET','visits',35,NULL,'{\"value\": \"01\"}',NULL,'2026-11-14 16:46:30'),(57,7,1,'REOPEN_CLINICAL','visits',34,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-14 16:47:08'),(58,7,1,'REOPEN_CLINICAL','visits',34,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-14 17:32:25'),(59,7,1,'REOPEN_CLINICAL','visits',34,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-14 17:32:57'),(60,4,1,'REOPEN_CLINICAL','visits',34,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-15 14:00:31'),(61,7,1,'REOPEN_CLINICAL','visits',34,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-15 14:24:18'),(62,7,1,'REOPEN_CLINICAL','visits',34,'{\"status\": \"WAITING_PAYMENT\"}','{\"reason\": \"Bác sĩ bổ sung chẩn đoán / điều trị\", \"status\": \"IN_EXAM\"}',NULL,'2026-11-15 14:29:41'),(63,4,1,'DELETE_BANK_ACCOUNT','branch_bank_accounts',1,'{\"bankBin\": \"970422\", \"bankName\": \"MBBank (Quân đội)\", \"branchId\": 1, \"isActive\": true, \"accountId\": 1, \"isDefault\": true, \"accountNumber\": \"0394151684\", \"accountHolderName\": \"HOANG QUANG HUY\"}',NULL,'0:0:0:0:0:0:0:1','2026-11-19 09:48:43'),(64,4,1,'DELETE_BANK_ACCOUNT','branch_bank_accounts',4,'{\"bankBin\": \"970448\", \"bankName\": \"OCB (Phương Đông)\", \"branchId\": 1, \"isActive\": true, \"accountId\": 4, \"isDefault\": false, \"accountNumber\": \"0394151684\", \"accountHolderName\": \"TESTNGANHANG2\"}',NULL,'0:0:0:0:0:0:0:1','2026-11-19 09:48:47'),(65,4,498,'DELETE_BANK_ACCOUNT','branch_bank_accounts',3,'{\"bankBin\": \"970436\", \"bankName\": \"Ngân hàng TMCP Ngoại thương Việt Nam\", \"branchId\": 498, \"isActive\": true, \"accountId\": 3, \"isDefault\": true, \"accountNumber\": \"0021001234563\", \"accountHolderName\": \"NHA KHOA CUONG VIET\"}',NULL,'0:0:0:0:0:0:0:1','2026-11-19 09:49:13'),(66,4,2,'DELETE_BANK_ACCOUNT','branch_bank_accounts',2,'{\"bankBin\": \"970436\", \"bankName\": \"Ngân hàng TMCP Ngoại thương Việt Nam\", \"branchId\": 2, \"isActive\": true, \"accountId\": 2, \"isDefault\": true, \"accountNumber\": \"0011001234562\", \"accountHolderName\": \"NHA KHOA CUONG VIET\"}',NULL,'0:0:0:0:0:0:0:1','2026-11-19 09:49:25'),(67,4,1,'DELETE_BANK_ACCOUNT','branch_bank_accounts',5,'{\"bankBin\": \"970436\", \"bankName\": \"Vietcombank (Ngoại thương Việt Nam)\", \"branchId\": 1, \"isActive\": true, \"accountId\": 5, \"isDefault\": true, \"accountNumber\": \"0394151684\", \"accountHolderName\": \"HOANG QUANG HUY\"}',NULL,'0:0:0:0:0:0:0:1','2026-11-19 09:51:48'),(68,4,498,'CHECK_IN_APPOINTMENT','visits',37,NULL,'{\"emergency\": false, \"profileId\": 18, \"visitStatus\": \"WAITING\", \"appointmentId\": 45, \"isBookedAndOnTime\": true, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-20 09:19:49'),(69,4,498,'CHECK_IN_APPOINTMENT','visits',38,NULL,'{\"emergency\": false, \"profileId\": 17, \"visitStatus\": \"WAITING\", \"appointmentId\": 46, \"isBookedAndOnTime\": true, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-20 09:20:07'),(70,4,498,'ISSUE_EXAM_TICKET','visits',37,NULL,'{\"value\": \"P-01\"}',NULL,'2026-11-20 09:20:49'),(71,4,498,'ISSUE_EXAM_TICKET','visits',38,NULL,'{\"value\": \"P-02\"}',NULL,'2026-11-20 09:20:51'),(72,NULL,498,'QUEUE_AUTO_CALL','queue_tickets',14,'{\"status\": \"WAITING\"}','{\"status\": \"CALLED\", \"visitId\": 37, \"calledAt\": \"2026-11-20T10:50:59.843708\", \"doctorId\": 8, \"displayNumber\": \"P-01\"}',NULL,'2026-11-20 10:51:00'),(73,4,1,'CHECK_IN_APPOINTMENT','visits',39,NULL,'{\"emergency\": false, \"profileId\": 5, \"visitStatus\": \"WAITING\", \"appointmentId\": 47, \"isBookedAndOnTime\": false, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-20 12:34:42'),(74,4,1,'ASSIGN_VISIT','visits',39,'{\"value\": \"doctor=,room=null,chair=null\"}','{\"value\": \"doctor=16,room=3,chair=3\"}',NULL,'2026-11-20 12:34:46'),(75,4,1,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',16,'{}','{\"visitId\": 39, \"isEmergency\": false, \"displayNumber\": \"01\", \"priorityScore\": 25}',NULL,'2026-11-20 12:34:46'),(76,4,1,'QUEUE_AUTO_CALL','queue_tickets',16,'{\"status\": \"WAITING\"}','{\"status\": \"CALLED\", \"visitId\": 39, \"calledAt\": \"2026-11-20T12:34:46.079931800\", \"doctorId\": 16, \"displayNumber\": \"01\"}',NULL,'2026-11-20 12:34:46'),(77,269,1,'QUEUE_START','queue_tickets',16,'{\"status\": \"CALLED\"}','{\"status\": \"IN_SERVICE\", \"visitId\": 39, \"doctorId\": 16, \"displayNumber\": \"01\"}',NULL,'2026-11-20 12:35:43'),(78,4,1,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',17,'{}','{\"visitId\": 40, \"isEmergency\": false, \"displayNumber\": \"02\", \"priorityScore\": 25}',NULL,'2026-11-20 12:36:41'),(79,4,1,'CHECK_IN_APPOINTMENT','visits',40,NULL,'{\"emergency\": false, \"profileId\": 9, \"visitStatus\": \"WAITING\", \"appointmentId\": 48, \"isBookedAndOnTime\": false, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-20 12:36:41'),(80,4,1,'TRANSFER_DOCTOR_QUEUE','visits',40,'{\"value\": \"doctor=8,room=null,chair=null\"}','{\"value\": \"doctor=16,room=null,chair=null,reason=4ggggggggggggg\"}',NULL,'2026-11-20 12:38:13'),(81,269,1,'QUEUE_AUTO_CALL','queue_tickets',17,'{\"status\": \"WAITING\"}','{\"status\": \"CALLED\", \"visitId\": 40, \"calledAt\": \"2026-11-20T12:38:46.705895400\", \"doctorId\": 16, \"displayNumber\": \"02\"}',NULL,'2026-11-20 12:38:47'),(82,269,1,'QUEUE_START','queue_tickets',17,'{\"status\": \"CALLED\"}','{\"status\": \"IN_SERVICE\", \"visitId\": 40, \"doctorId\": 16, \"displayNumber\": \"02\"}',NULL,'2026-11-20 12:38:55'),(83,4,1,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',18,'{}','{\"visitId\": 41, \"isEmergency\": false, \"displayNumber\": \"03\", \"priorityScore\": 25}',NULL,'2026-11-20 13:59:35'),(84,4,1,'CHECK_IN_APPOINTMENT','visits',41,NULL,'{\"emergency\": false, \"profileId\": 6, \"visitStatus\": \"WAITING\", \"appointmentId\": 50, \"isBookedAndOnTime\": false, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-20 13:59:35'),(85,4,1,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',19,'{}','{\"visitId\": 42, \"isEmergency\": false, \"displayNumber\": \"04\", \"priorityScore\": 25}',NULL,'2026-11-20 14:00:14'),(86,4,1,'CHECK_IN_APPOINTMENT','visits',42,NULL,'{\"emergency\": false, \"profileId\": 1, \"visitStatus\": \"WAITING\", \"appointmentId\": 54, \"isBookedAndOnTime\": false, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-20 14:00:14'),(87,4,1,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',20,'{}','{\"visitId\": 43, \"isEmergency\": false, \"displayNumber\": \"05\", \"priorityScore\": 25}',NULL,'2026-11-20 14:04:47'),(88,4,1,'QUEUE_AUTO_CALL','queue_tickets',20,'{\"status\": \"WAITING\"}','{\"status\": \"CALLED\", \"visitId\": 43, \"calledAt\": \"2026-11-20T14:04:46.891134200\", \"doctorId\": 16, \"displayNumber\": \"05\"}',NULL,'2026-11-20 14:04:47'),(89,4,1,'CHECK_IN_APPOINTMENT','visits',43,NULL,'{\"emergency\": false, \"profileId\": 4, \"visitStatus\": \"WAITING\", \"appointmentId\": 55, \"isBookedAndOnTime\": false, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-20 14:04:47'),(90,4,1,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',21,'{}','{\"visitId\": 44, \"isEmergency\": false, \"displayNumber\": \"06\", \"priorityScore\": 25}',NULL,'2026-11-20 14:05:02'),(91,4,1,'CHECK_IN_APPOINTMENT','visits',44,NULL,'{\"emergency\": false, \"profileId\": 2, \"visitStatus\": \"WAITING\", \"appointmentId\": 56, \"isBookedAndOnTime\": false, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-20 14:05:02'),(92,4,1,'QUEUE_START','queue_tickets',20,'{\"status\": \"CALLED\"}','{\"status\": \"IN_SERVICE\", \"visitId\": 43, \"doctorId\": 16, \"displayNumber\": \"05\"}',NULL,'2026-11-20 14:06:32'),(93,4,1,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',22,'{}','{\"visitId\": 45, \"isEmergency\": false, \"displayNumber\": \"07\", \"priorityScore\": 25}',NULL,'2026-11-20 14:07:44'),(94,4,1,'CHECK_IN_APPOINTMENT','visits',45,NULL,'{\"emergency\": false, \"profileId\": 19, \"visitStatus\": \"WAITING\", \"appointmentId\": 57, \"isBookedAndOnTime\": false, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-20 14:07:44'),(95,4,1,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',23,'{}','{\"visitId\": 46, \"isEmergency\": false, \"displayNumber\": \"01\", \"priorityScore\": 25}',NULL,'2026-11-21 15:15:14'),(96,4,1,'CHECK_IN_APPOINTMENT','visits',46,NULL,'{\"emergency\": false, \"profileId\": 18, \"visitStatus\": \"WAITING\", \"appointmentId\": 59, \"isBookedAndOnTime\": false, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-21 15:15:14'),(97,4,1,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',24,'{}','{\"visitId\": 47, \"isEmergency\": false, \"displayNumber\": \"02\", \"priorityScore\": 25}',NULL,'2026-11-21 15:15:18'),(98,4,1,'CHECK_IN_APPOINTMENT','visits',47,NULL,'{\"emergency\": false, \"profileId\": 20, \"visitStatus\": \"WAITING\", \"appointmentId\": 58, \"isBookedAndOnTime\": false, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-21 15:15:18'),(99,4,1,'QUEUE_EMERGENCY','queue_tickets',24,'{\"status\": \"WAITING\", \"isEmergency\": false}','{\"reason\": \"Ca cấp cứu đau răng cấp tính cần xử lý ngay\", \"status\": \"WAITING\", \"visitId\": 47, \"doctorId\": 16, \"reportedAt\": \"21/11/2026 15:17:51\", \"reportedBy\": \"admin1\", \"isEmergency\": true, \"patientName\": \"patient1\", \"displayNumber\": \"02\", \"priorityScore\": 100, \"reportedByUserId\": 4}',NULL,'2026-11-21 15:17:51'),(100,4,1,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',25,'{}','{\"visitId\": 48, \"isEmergency\": false, \"displayNumber\": \"02\", \"priorityScore\": 25}',NULL,'2026-11-21 15:21:15'),(101,4,1,'CHECK_IN_APPOINTMENT','visits',48,NULL,'{\"emergency\": false, \"profileId\": 2, \"visitStatus\": \"WAITING\", \"appointmentId\": 60, \"isBookedAndOnTime\": false, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-21 15:21:15'),(102,NULL,1,'QUEUE_AUTO_CALL','queue_tickets',23,'{\"status\": \"WAITING\"}','{\"status\": \"CALLED\", \"visitId\": 46, \"calledAt\": \"2026-11-21T15:29:10.536074800\", \"doctorId\": 8, \"displayNumber\": \"01\"}',NULL,'2026-11-21 15:29:11'),(103,NULL,1,'QUEUE_AUTO_CALL','queue_tickets',24,'{\"status\": \"WAITING\"}','{\"status\": \"CALLED\", \"visitId\": 47, \"calledAt\": \"2026-11-21T15:29:10.652107\", \"doctorId\": 16, \"displayNumber\": \"02\"}',NULL,'2026-11-21 15:29:11'),(104,269,1,'QUEUE_START','queue_tickets',24,'{\"status\": \"CALLED\"}','{\"status\": \"IN_SERVICE\", \"visitId\": 47, \"doctorId\": 16, \"displayNumber\": \"02\"}',NULL,'2026-11-21 15:29:46'),(105,4,1,'QUEUE_START','queue_tickets',23,'{\"status\": \"CALLED\"}','{\"status\": \"IN_SERVICE\", \"visitId\": 46, \"doctorId\": 8, \"displayNumber\": \"01\"}',NULL,'2026-11-21 18:08:27'),(106,4,1,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',26,'{}','{\"visitId\": 49, \"isEmergency\": false, \"displayNumber\": \"01\", \"priorityScore\": 25}',NULL,'2026-11-22 08:11:23'),(107,4,1,'QUEUE_AUTO_CALL','queue_tickets',26,'{\"status\": \"WAITING\"}','{\"status\": \"CALLED\", \"visitId\": 49, \"calledAt\": \"2026-11-22T08:11:23.223505600\", \"doctorId\": 16, \"displayNumber\": \"01\"}',NULL,'2026-11-22 08:11:23'),(108,4,1,'CHECK_IN_APPOINTMENT','visits',49,NULL,'{\"emergency\": false, \"profileId\": 20, \"visitStatus\": \"WAITING\", \"appointmentId\": 61, \"isBookedAndOnTime\": false, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-22 08:11:23'),(109,4,1,'QUEUE_START','queue_tickets',26,'{\"status\": \"CALLED\"}','{\"status\": \"IN_SERVICE\", \"visitId\": 49, \"doctorId\": 16, \"displayNumber\": \"01\"}',NULL,'2026-11-22 08:11:36'),(110,4,1,'WORKFLOW_CREATE','workflow_executions',5,NULL,'{\"steps\": 4, \"version\": 1, \"visitId\": 49, \"template\": \"Phục hình mão sứ Zirconia\"}','127.0.0.1','2026-11-22 09:20:17'),(111,4,1,'WORKFLOW_STEP_START','workflow_step_executions',19,'{\"status\": \"PENDING\"}','{\"note\": null, \"status\": \"IN_PROGRESS\", \"stepName\": \"Khám lâm sàng cùi răng\"}','127.0.0.1','2026-11-22 09:20:50'),(112,4,1,'WORKFLOW_STEP_COMPLETE','workflow_step_executions',19,'{\"status\": \"IN_PROGRESS\"}','{\"note\": null, \"status\": \"COMPLETED\", \"stepName\": \"Khám lâm sàng cùi răng\"}','127.0.0.1','2026-11-22 09:20:50'),(113,4,1,'WORKFLOW_CREATE','workflow_executions',6,NULL,'{\"steps\": 4, \"version\": 1, \"visitId\": 49, \"template\": \"Phục hình mão sứ Zirconia\", \"planItemId\": 75, \"planStageId\": 51}','127.0.0.1','2026-11-22 09:26:53'),(114,4,1,'WORKFLOW_STEP_START','workflow_step_executions',20,'{\"status\": \"PENDING\"}','{\"note\": null, \"status\": \"IN_PROGRESS\", \"stepName\": \"X-quang kiểm tra mô quanh chóp\"}','127.0.0.1','2026-11-22 09:27:16'),(115,4,1,'WORKFLOW_STEP_COMPLETE','workflow_step_executions',20,'{\"status\": \"IN_PROGRESS\"}','{\"note\": null, \"status\": \"COMPLETED\", \"stepName\": \"X-quang kiểm tra mô quanh chóp\"}','127.0.0.1','2026-11-22 09:50:11'),(116,4,1,'WORKFLOW_STEP_START','workflow_step_executions',21,'{\"status\": \"PENDING\"}','{\"note\": null, \"status\": \"IN_PROGRESS\", \"stepName\": \"Thử mão\"}','127.0.0.1','2026-11-22 09:50:19'),(117,4,1,'WORKFLOW_STEP_COMPLETE','workflow_step_executions',21,'{\"status\": \"IN_PROGRESS\"}','{\"note\": null, \"status\": \"COMPLETED\", \"stepName\": \"Thử mão\"}','127.0.0.1','2026-11-22 09:50:19'),(118,4,1,'WORKFLOW_STEP_START','workflow_step_executions',22,'{\"status\": \"PENDING\"}','{\"note\": null, \"status\": \"IN_PROGRESS\", \"stepName\": \"Gắn cố định & Dặn dò\"}','127.0.0.1','2026-11-22 09:50:23'),(119,4,1,'WORKFLOW_STEP_COMPLETE','workflow_step_executions',22,'{\"status\": \"IN_PROGRESS\"}','{\"note\": null, \"status\": \"COMPLETED\", \"stepName\": \"Gắn cố định & Dặn dò\"}','127.0.0.1','2026-11-22 09:50:23'),(120,4,1,'WORKFLOW_COMPLETE','workflow_executions',5,NULL,'{\"status\": \"COMPLETED\", \"visitId\": 47}','127.0.0.1','2026-11-22 09:50:23'),(121,4,NULL,'COMBO_SAVE','service_combos',1,NULL,'{\"items\": 2, \"comboCode\": \"CB-NR-01\", \"comboName\": \"Combo Niềng răng 1 (Tiêu chuẩn)\"}','127.0.0.1','2026-11-22 10:01:56'),(122,4,NULL,'COMBO_SAVE','service_combos',2,NULL,'{\"items\": 3, \"comboCode\": \"CB-NR-02\", \"comboName\": \"Combo Niềng răng 2 nhổ răng\"}','127.0.0.1','2026-11-22 10:04:50'),(123,4,1,'WORKFLOW_STEP_START','workflow_step_executions',23,'{\"status\": \"PENDING\"}','{\"note\": null, \"status\": \"IN_PROGRESS\", \"stepName\": \"Khám lâm sàng cùi răng\"}','127.0.0.1','2026-11-22 10:07:42'),(124,4,1,'WORKFLOW_STEP_COMPLETE','workflow_step_executions',23,'{\"status\": \"IN_PROGRESS\"}','{\"note\": null, \"status\": \"COMPLETED\", \"stepName\": \"Khám lâm sàng cùi răng\"}','127.0.0.1','2026-11-22 10:07:42'),(125,4,1,'WORKFLOW_STEP_START','workflow_step_executions',24,'{\"status\": \"PENDING\"}','{\"note\": null, \"status\": \"IN_PROGRESS\", \"stepName\": \"X-quang kiểm tra mô quanh chóp\"}','127.0.0.1','2026-11-22 10:08:25'),(126,4,1,'WORKFLOW_STEP_COMPLETE','workflow_step_executions',24,'{\"status\": \"IN_PROGRESS\"}','{\"note\": null, \"status\": \"COMPLETED\", \"stepName\": \"X-quang kiểm tra mô quanh chóp\"}','127.0.0.1','2026-11-22 10:08:25'),(127,4,1,'WORKFLOW_STEP_SAVE_DRAFT','workflow_step_executions',25,'{\"status\": \"PENDING\"}','{\"note\": null, \"status\": \"IN_PROGRESS\", \"stepName\": \"Thử mão\"}','127.0.0.1','2026-11-22 10:09:42'),(128,4,1,'WORKFLOW_ADHOC_ADD','workflow_executions',2,NULL,'{\"frameKey\": \"PROSTHETICS_LABO\", \"position\": 5, \"stepName\": \"găn rang\"}','127.0.0.1','2026-11-22 10:27:42'),(129,4,NULL,'COMBO_SAVE','service_combos',3,NULL,'{\"items\": 2, \"comboCode\": \"CB-NR-01\", \"comboName\": \"Combo Niềng răng 1\"}','127.0.0.1','2026-11-22 11:09:41'),(130,4,NULL,'COMBO_SAVE','service_combos',4,NULL,'{\"items\": 3, \"comboCode\": \"CB-NR-02\", \"comboName\": \"Combo Niềng răng 2 nhổ răng khôn\"}','127.0.0.1','2026-11-22 11:10:28'),(131,4,1,'WORKFLOW_CREATE','workflow_executions',7,NULL,'{\"steps\": 4, \"version\": 3, \"visitId\": 52, \"template\": \"Phục hình mão sứ Zirconia\", \"planItemId\": 83, \"planStageId\": 53}','127.0.0.1','2026-11-22 11:11:59'),(132,4,1,'WORKFLOW_STEP_START','workflow_step_executions',28,'{\"status\": \"PENDING\"}','{\"note\": null, \"status\": \"IN_PROGRESS\", \"stepName\": \"Khám lâm sàng cùi răng\"}','127.0.0.1','2026-11-22 11:12:11'),(133,4,1,'WORKFLOW_STEP_COMPLETE','workflow_step_executions',28,'{\"status\": \"IN_PROGRESS\"}','{\"note\": null, \"status\": \"COMPLETED\", \"stepName\": \"Khám lâm sàng cùi răng\"}','127.0.0.1','2026-11-22 11:12:11'),(134,4,1,'WORKFLOW_STEP_START','workflow_step_executions',29,'{\"status\": \"PENDING\"}','{\"note\": null, \"status\": \"IN_PROGRESS\", \"stepName\": \"X-quang kiểm tra mô quanh chóp\"}','127.0.0.1','2026-11-22 11:12:29'),(135,4,1,'WORKFLOW_STEP_COMPLETE','workflow_step_executions',29,'{\"status\": \"IN_PROGRESS\"}','{\"note\": null, \"status\": \"COMPLETED\", \"stepName\": \"X-quang kiểm tra mô quanh chóp\"}','127.0.0.1','2026-11-22 11:12:29'),(136,4,1,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',27,'{}','{\"visitId\": 57, \"isEmergency\": false, \"displayNumber\": \"02\", \"priorityScore\": 25}',NULL,'2026-11-22 11:22:28'),(137,4,1,'QUEUE_AUTO_CALL','queue_tickets',27,'{\"status\": \"WAITING\"}','{\"status\": \"CALLED\", \"visitId\": 57, \"calledAt\": \"2026-11-22T11:22:27.723037900\", \"doctorId\": 16, \"displayNumber\": \"02\"}',NULL,'2026-11-22 11:22:28'),(138,4,1,'CHECK_IN_APPOINTMENT','visits',57,NULL,'{\"emergency\": false, \"profileId\": 16, \"visitStatus\": \"WAITING\", \"appointmentId\": 64, \"isBookedAndOnTime\": false, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-22 11:22:28'),(139,4,1,'QUEUE_START','queue_tickets',27,'{\"status\": \"CALLED\"}','{\"status\": \"IN_SERVICE\", \"visitId\": 57, \"doctorId\": 16, \"displayNumber\": \"02\"}',NULL,'2026-11-22 11:23:00'),(140,269,1,'WORKFLOW_CREATE','workflow_executions',8,NULL,'{\"steps\": 4, \"version\": 4, \"visitId\": 57, \"template\": \"Phục hình mão sứ Zirconia\", \"planItemId\": 93, \"planStageId\": 57}','127.0.0.1','2026-11-22 14:03:15'),(141,269,1,'WORKFLOW_STEP_START','workflow_step_executions',32,'{\"status\": \"PENDING\"}','{\"note\": null, \"status\": \"IN_PROGRESS\", \"stepName\": \"Khám lâm sàng cùi răng\"}','127.0.0.1','2026-11-22 14:03:26'),(142,269,1,'WORKFLOW_STEP_COMPLETE','workflow_step_executions',32,'{\"status\": \"IN_PROGRESS\"}','{\"note\": null, \"status\": \"COMPLETED\", \"stepName\": \"Khám lâm sàng cùi răng\"}','127.0.0.1','2026-11-22 14:03:26'),(143,269,1,'WORKFLOW_STEP_START','workflow_step_executions',33,'{\"status\": \"PENDING\"}','{\"note\": null, \"status\": \"IN_PROGRESS\", \"stepName\": \"X-quang kiểm tra mô quanh chóp\"}','127.0.0.1','2026-11-22 14:03:56'),(144,269,1,'WORKFLOW_STEP_COMPLETE','workflow_step_executions',33,'{\"status\": \"IN_PROGRESS\"}','{\"note\": null, \"status\": \"COMPLETED\", \"stepName\": \"X-quang kiểm tra mô quanh chóp\"}','127.0.0.1','2026-11-22 14:04:28'),(145,269,1,'WORKFLOW_CREATE','workflow_executions',9,NULL,'{\"steps\": 4, \"version\": 5, \"visitId\": 57, \"template\": \"Phục hình mão sứ Zirconia\", \"planItemId\": 101, \"planStageId\": 60}','127.0.0.1','2026-11-22 14:18:10'),(146,269,1,'WORKFLOW_STEP_START','workflow_step_executions',36,'{\"status\": \"PENDING\"}','{\"note\": null, \"status\": \"IN_PROGRESS\", \"stepName\": \"Khám lâm sàng cùi răng\"}','127.0.0.1','2026-11-22 14:18:49'),(147,269,1,'WORKFLOW_STEP_COMPLETE','workflow_step_executions',36,'{\"status\": \"IN_PROGRESS\"}','{\"note\": null, \"status\": \"COMPLETED\", \"stepName\": \"Khám lâm sàng cùi răng\"}','127.0.0.1','2026-11-22 14:18:49'),(148,269,1,'WORKFLOW_STEP_START','workflow_step_executions',37,'{\"status\": \"PENDING\"}','{\"note\": null, \"status\": \"IN_PROGRESS\", \"stepName\": \"X-quang kiểm tra mô quanh chóp\"}','127.0.0.1','2026-11-22 14:19:27'),(149,269,1,'WORKFLOW_STEP_COMPLETE','workflow_step_executions',37,'{\"status\": \"IN_PROGRESS\"}','{\"note\": null, \"status\": \"COMPLETED\", \"stepName\": \"X-quang kiểm tra mô quanh chóp\"}','127.0.0.1','2026-11-22 14:19:27'),(150,4,1,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',28,'{}','{\"visitId\": 58, \"isEmergency\": false, \"displayNumber\": \"01\", \"priorityScore\": 25}',NULL,'2026-11-25 22:30:26'),(151,4,1,'QUEUE_AUTO_CALL','queue_tickets',28,'{\"status\": \"WAITING\"}','{\"status\": \"CALLED\", \"visitId\": 58, \"calledAt\": \"2026-11-25T22:30:25.757882700\", \"doctorId\": 8, \"displayNumber\": \"01\"}',NULL,'2026-11-25 22:30:26'),(152,4,1,'CHECK_IN_APPOINTMENT','visits',58,NULL,'{\"emergency\": false, \"profileId\": 4, \"visitStatus\": \"WAITING\", \"appointmentId\": 65, \"isBookedAndOnTime\": false, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-25 22:30:26'),(153,4,1,'QUEUE_START','queue_tickets',28,'{\"status\": \"CALLED\"}','{\"status\": \"IN_SERVICE\", \"visitId\": 58, \"doctorId\": 8, \"displayNumber\": \"01\"}',NULL,'2026-11-25 22:30:54'),(154,4,1,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',29,'{}','{\"visitId\": 59, \"isEmergency\": false, \"displayNumber\": \"02\", \"priorityScore\": 25}',NULL,'2026-11-25 22:34:53'),(155,4,1,'CHECK_IN_APPOINTMENT','visits',59,NULL,'{\"emergency\": false, \"profileId\": 6, \"visitStatus\": \"WAITING\", \"appointmentId\": 66, \"isBookedAndOnTime\": false, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-25 22:34:53'),(156,4,NULL,'COMBO_SAVE','service_combos',5,NULL,'{\"items\": 2, \"comboCode\": \"CB-03\", \"comboName\": \"1111111111\"}','127.0.0.1','2026-11-25 22:43:15'),(157,4,1,'WORKFLOW_CREATE','workflow_executions',10,NULL,'{\"steps\": 3, \"version\": 1, \"visitId\": 58, \"template\": \"1\", \"planItemId\": 109, \"planStageId\": 63}','127.0.0.1','2026-11-25 22:48:33'),(158,4,1,'WORKFLOW_CREATE','workflow_executions',11,NULL,'{\"steps\": 1, \"version\": 1, \"visitId\": 58, \"template\": \"Lấy máu xét nghiệm\", \"planItemId\": 112, \"planStageId\": 64}','127.0.0.1','2026-11-25 22:49:30'),(159,4,1,'WORKFLOW_CREATE','workflow_executions',12,NULL,'{\"steps\": 3, \"version\": 1, \"visitId\": 58, \"template\": \"1\", \"planItemId\": 110, \"planStageId\": 63}','127.0.0.1','2026-11-25 22:57:24'),(160,4,1,'WORKFLOW_STEP_START','workflow_step_executions',44,'{\"status\": \"PENDING\"}','{\"note\": null, \"status\": \"IN_PROGRESS\", \"stepName\": \"Khám lâm sàng và giải thích\"}','127.0.0.1','2026-11-25 23:00:00'),(161,4,1,'WORKFLOW_STEP_COMPLETE','workflow_step_executions',44,'{\"status\": \"IN_PROGRESS\"}','{\"note\": null, \"status\": \"COMPLETED\", \"stepName\": \"Khám lâm sàng và giải thích\"}','127.0.0.1','2026-11-25 23:00:00'),(162,4,1,'WORKFLOW_STEP_START','workflow_step_executions',45,'{\"status\": \"PENDING\"}','{\"note\": null, \"status\": \"IN_PROGRESS\", \"stepName\": \"x-quang\"}','127.0.0.1','2026-11-25 23:00:13'),(163,4,1,'WORKFLOW_STEP_COMPLETE','workflow_step_executions',45,'{\"status\": \"IN_PROGRESS\"}','{\"note\": null, \"status\": \"COMPLETED\", \"stepName\": \"x-quang\"}','127.0.0.1','2026-11-25 23:00:13'),(164,4,1,'WORKFLOW_STEP_START','workflow_step_executions',46,'{\"status\": \"PENDING\"}','{\"note\": null, \"status\": \"IN_PROGRESS\", \"stepName\": \"nhổ răng\"}','127.0.0.1','2026-11-25 23:00:17'),(165,4,1,'WORKFLOW_STEP_COMPLETE','workflow_step_executions',46,'{\"status\": \"IN_PROGRESS\"}','{\"note\": null, \"status\": \"COMPLETED\", \"stepName\": \"nhổ răng\"}','127.0.0.1','2026-11-25 23:00:17'),(166,4,1,'WORKFLOW_COMPLETE','workflow_executions',12,NULL,'{\"status\": \"COMPLETED\", \"visitId\": 58}','127.0.0.1','2026-11-25 23:00:17'),(167,4,1,'QUEUE_AUTO_CALL','queue_tickets',29,'{\"status\": \"WAITING\"}','{\"status\": \"CALLED\", \"visitId\": 59, \"calledAt\": \"2026-11-25T23:02:08.882877200\", \"doctorId\": 9, \"displayNumber\": \"02\"}',NULL,'2026-11-25 23:02:09'),(168,4,1,'QUEUE_START','queue_tickets',29,'{\"status\": \"CALLED\"}','{\"status\": \"IN_SERVICE\", \"visitId\": 59, \"doctorId\": 9, \"displayNumber\": \"02\"}',NULL,'2026-11-25 23:02:09'),(169,4,1,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',30,'{}','{\"visitId\": 60, \"isEmergency\": false, \"displayNumber\": \"01\", \"priorityScore\": 25}',NULL,'2026-11-26 10:53:50'),(170,4,1,'QUEUE_AUTO_CALL','queue_tickets',30,'{\"status\": \"WAITING\"}','{\"status\": \"CALLED\", \"visitId\": 60, \"calledAt\": \"2026-11-26T10:53:49.678458400\", \"doctorId\": 8, \"displayNumber\": \"01\"}',NULL,'2026-11-26 10:53:50'),(171,4,1,'CHECK_IN_APPOINTMENT','visits',60,NULL,'{\"emergency\": false, \"profileId\": 30, \"visitStatus\": \"WAITING\", \"appointmentId\": 67, \"isBookedAndOnTime\": false, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-26 10:53:50'),(172,4,1,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',31,'{}','{\"visitId\": 61, \"isEmergency\": false, \"displayNumber\": \"01\", \"priorityScore\": 50}',NULL,'2026-11-28 16:06:38'),(173,4,1,'QUEUE_AUTO_CALL','queue_tickets',31,'{\"status\": \"WAITING\"}','{\"status\": \"CALLED\", \"visitId\": 61, \"calledAt\": \"2026-11-28T16:06:37.745128400\", \"doctorId\": 8, \"displayNumber\": \"01\"}',NULL,'2026-11-28 16:06:38'),(174,4,1,'CHECK_IN_APPOINTMENT','visits',61,NULL,'{\"emergency\": false, \"profileId\": 2, \"visitStatus\": \"WAITING\", \"appointmentId\": 68, \"isBookedAndOnTime\": false, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-28 16:06:38'),(175,4,498,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',37,'{}','{\"visitId\": 67, \"isEmergency\": false, \"displayNumber\": \"01\", \"priorityScore\": 50}',NULL,'2026-11-28 16:40:29'),(176,4,498,'CHECK_IN_WALK_IN','visits',67,NULL,'{\"profileId\": 39, \"visitType\": \"WALK_IN\", \"isEmergency\": false, \"visitStatus\": \"WAITING\", \"initialSymptoms\": \"khám răng\", \"isBookedAndOnTime\": false}',NULL,'2026-11-28 16:40:29'),(177,4,499,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',38,'{}','{\"visitId\": 68, \"isEmergency\": false, \"displayNumber\": \"06\", \"priorityScore\": 50}',NULL,'2026-11-28 16:41:24'),(178,4,499,'CHECK_IN_WALK_IN','visits',68,NULL,'{\"profileId\": 38, \"visitType\": \"WALK_IN\", \"isEmergency\": false, \"visitStatus\": \"WAITING\", \"initialSymptoms\": \"khám răng\", \"isBookedAndOnTime\": false}',NULL,'2026-11-28 16:41:24'),(179,4,1,'REMOVE_DOCTOR_SHIFT_ROOM','doctor_shift_assignments',31,'{\"roomId\": 1, \"status\": \"ACTIVE\", \"staffId\": 9}','{\"status\": \"CANCELLED\"}','127.0.0.1','2026-11-28 16:42:37'),(180,4,1,'REMOVE_DOCTOR_SHIFT_ROOM','doctor_shift_assignments',73,'{\"roomId\": 1, \"status\": \"ACTIVE\", \"staffId\": 17}','{\"status\": \"CANCELLED\"}','127.0.0.1','2026-11-28 16:42:40'),(181,4,1,'REMOVE_DOCTOR_SHIFT_ROOM','doctor_shift_assignments',94,'{\"roomId\": 1, \"status\": \"ACTIVE\", \"staffId\": 18}','{\"status\": \"CANCELLED\"}','127.0.0.1','2026-11-28 16:42:43'),(182,4,1,'REMOVE_DOCTOR_SHIFT_ROOM','doctor_shift_assignments',32,'{\"roomId\": 1, \"status\": \"ACTIVE\", \"staffId\": 9}','{\"status\": \"CANCELLED\"}','127.0.0.1','2026-11-28 16:42:48'),(183,4,1,'REMOVE_DOCTOR_SHIFT_ROOM','doctor_shift_assignments',74,'{\"roomId\": 1, \"status\": \"ACTIVE\", \"staffId\": 17}','{\"status\": \"CANCELLED\"}','127.0.0.1','2026-11-28 16:42:51'),(184,4,1,'REMOVE_DOCTOR_SHIFT_ROOM','doctor_shift_assignments',95,'{\"roomId\": 1, \"status\": \"ACTIVE\", \"staffId\": 18}','{\"status\": \"CANCELLED\"}','127.0.0.1','2026-11-28 16:42:54'),(185,4,499,'REMOVE_DOCTOR_SHIFT_ROOM','doctor_shift_assignments',144,'{\"roomId\": 9, \"status\": \"ACTIVE\", \"staffId\": 26}','{\"status\": \"CANCELLED\"}','127.0.0.1','2026-11-28 16:45:57'),(186,4,499,'REMOVE_DOCTOR_SHIFT_ROOM','doctor_shift_assignments',143,'{\"roomId\": 8, \"status\": \"ACTIVE\", \"staffId\": 24}','{\"status\": \"CANCELLED\"}','127.0.0.1','2026-11-28 16:46:06'),(187,4,499,'REMOVE_DOCTOR_SHIFT_ROOM','doctor_shift_assignments',146,'{\"roomId\": 9, \"status\": \"ACTIVE\", \"staffId\": 26}','{\"status\": \"CANCELLED\"}','127.0.0.1','2026-11-28 16:46:44'),(188,4,499,'ASSIGN_VISIT','visits',68,'{\"value\": \"doctor=,room=null,chair=null\"}','{\"value\": \"doctor=26,room=9,chair=10\"}',NULL,'2026-11-28 16:47:24'),(189,4,499,'QUEUE_AUTO_CALL','queue_tickets',38,'{\"status\": \"WAITING\"}','{\"status\": \"CALLED\", \"visitId\": 68, \"calledAt\": \"2026-11-28T16:47:23.888020200\", \"doctorId\": 26, \"displayNumber\": \"06\"}',NULL,'2026-11-28 16:47:24'),(190,4,1,'REMOVE_DOCTOR_SHIFT_ROOM','doctor_shift_assignments',75,'{\"roomId\": 1, \"status\": \"ACTIVE\", \"staffId\": 17}','{\"status\": \"CANCELLED\"}','127.0.0.1','2026-11-28 17:00:53'),(191,285,499,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',39,'{}','{\"visitId\": 69, \"isEmergency\": false, \"displayNumber\": \"07\", \"priorityScore\": 50}',NULL,'2026-11-28 17:23:40'),(192,285,499,'QUEUE_AUTO_CALL','queue_tickets',39,'{\"status\": \"WAITING\"}','{\"status\": \"CALLED\", \"visitId\": 69, \"calledAt\": \"2026-11-28T17:23:39.991280700\", \"doctorId\": 24, \"displayNumber\": \"07\"}',NULL,'2026-11-28 17:23:40'),(193,285,499,'CHECK_IN_WALK_IN','visits',69,NULL,'{\"profileId\": 40, \"visitType\": \"WALK_IN\", \"isEmergency\": false, \"visitStatus\": \"WAITING\", \"initialSymptoms\": \"khám răng\", \"isBookedAndOnTime\": false}',NULL,'2026-11-28 17:23:40'),(194,281,499,'QUEUE_START','queue_tickets',39,'{\"status\": \"CALLED\"}','{\"status\": \"IN_SERVICE\", \"visitId\": 69, \"doctorId\": 24, \"displayNumber\": \"07\"}',NULL,'2026-11-28 17:25:12'),(195,281,499,'WORKFLOW_CREATE','workflow_executions',13,NULL,'{\"steps\": 3, \"version\": 1, \"visitId\": 69, \"template\": \"1\", \"planItemId\": 131, \"planStageId\": 72}','127.0.0.1','2026-11-28 17:27:20'),(196,4,1,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',40,'{}','{\"visitId\": 70, \"isEmergency\": false, \"displayNumber\": \"02\", \"priorityScore\": 50}',NULL,'2026-11-28 17:44:19'),(197,4,1,'CHECK_IN_APPOINTMENT','visits',70,NULL,'{\"emergency\": false, \"profileId\": 18, \"visitStatus\": \"WAITING\", \"appointmentId\": 70, \"isBookedAndOnTime\": false, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-28 17:44:19'),(198,4,1,'QUEUE_START','queue_tickets',31,'{\"status\": \"CALLED\"}','{\"status\": \"IN_SERVICE\", \"visitId\": 61, \"doctorId\": 8, \"displayNumber\": \"01\"}',NULL,'2026-11-28 17:45:05'),(199,4,1,'WORKFLOW_CREATE','workflow_executions',14,NULL,'{\"steps\": 3, \"version\": 3, \"visitId\": 61, \"template\": \"Nhổ răng\", \"planItemId\": 135, \"planStageId\": 74}','127.0.0.1','2026-11-28 17:48:33'),(200,4,1,'AUTO_ISSUE_EXAM_TICKET','queue_tickets',41,'{}','{\"visitId\": 71, \"isEmergency\": false, \"displayNumber\": \"03\", \"priorityScore\": 50}',NULL,'2026-11-28 17:59:53'),(201,4,1,'CHECK_IN_APPOINTMENT','visits',71,NULL,'{\"emergency\": false, \"profileId\": 37, \"visitStatus\": \"WAITING\", \"appointmentId\": 71, \"isBookedAndOnTime\": false, \"appointmentStatusBefore\": \"CONFIRMED\"}',NULL,'2026-11-28 17:59:53'),(202,4,1,'ASSIGN_VISIT','visits',70,'{\"value\": \"doctor=,room=null,chair=null\"}','{\"value\": \"doctor=8,room=1,chair=1\"}',NULL,'2026-11-28 18:00:04'),(203,4,1,'QUEUE_AUTO_CALL','queue_tickets',40,'{\"status\": \"WAITING\"}','{\"status\": \"CALLED\", \"visitId\": 70, \"calledAt\": \"2026-11-28T18:00:03.850065900\", \"doctorId\": 8, \"displayNumber\": \"02\"}',NULL,'2026-11-28 18:00:04'),(204,4,1,'QUEUE_START','queue_tickets',40,'{\"status\": \"CALLED\"}','{\"status\": \"IN_SERVICE\", \"visitId\": 70, \"doctorId\": 8, \"displayNumber\": \"02\"}',NULL,'2026-11-28 18:00:10'),(205,4,1,'WORKFLOW_CREATE','workflow_executions',15,NULL,'{\"steps\": 3, \"version\": 3, \"visitId\": 70, \"template\": \"Nhổ răng\", \"planItemId\": 141, \"planStageId\": 77}','127.0.0.1','2026-11-28 18:00:22'),(206,4,1,'BAN_USER_COMMENT','comment_bans',2,NULL,'{\"reason\": \"3\", \"expiresAt\": \"2026-12-05T22:03:11.773636100\", \"targetUser\": \"bn_bao\"}','0:0:0:0:0:0:0:1','2026-11-28 22:03:12'),(207,4,1,'RESTORE_COMMENT','comments',1,'{\"status\": \"DELETED\"}','{\"status\": \"ACTIVE\", \"restoredBy\": \"admin1\"}','0:0:0:0:0:0:0:1','2026-11-28 22:03:57'),(208,4,1,'REMOVE_DOCTOR_SHIFT_ROOM','doctor_shift_assignments',34,'{\"roomId\": 1, \"status\": \"ACTIVE\", \"staffId\": 9}','{\"status\": \"CANCELLED\"}','127.0.0.1','2026-11-28 22:13:40'),(209,4,1,'REMOVE_DOCTOR_SHIFT_ROOM','doctor_shift_assignments',76,'{\"roomId\": 1, \"status\": \"ACTIVE\", \"staffId\": 17}','{\"status\": \"CANCELLED\"}','127.0.0.1','2026-11-28 22:19:00');
/*!40000 ALTER TABLE `system_audit_logs` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `system_notifications`
--

DROP TABLE IF EXISTS `system_notifications`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `system_notifications` (
  `notification_id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `title` varchar(200) NOT NULL,
  `message` text NOT NULL,
  `notification_type` enum('APPOINTMENT','CUSTOMER_CARE','LAB_RESULT','LEAVE_APPROVAL','PAYROLL','SYSTEM') NOT NULL,
  `is_read` tinyint(1) NOT NULL DEFAULT '0',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `action_url` varchar(255) DEFAULT NULL,
  `branch_id` bigint DEFAULT NULL,
  `priority_level` varchar(20) DEFAULT NULL,
  `read_at` datetime(6) DEFAULT NULL,
  `task_id` bigint DEFAULT NULL,
  PRIMARY KEY (`notification_id`),
  KEY `fk_notif_user` (`user_id`),
  CONSTRAINT `fk_notif_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=186 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `system_notifications`
--

LOCK TABLES `system_notifications` WRITE;
/*!40000 ALTER TABLE `system_notifications` DISABLE KEYS */;
INSERT INTO `system_notifications` VALUES (1,1,'Chào mừng đến với CV-DCMS','Hệ thống đã sẵn sàng dữ liệu mẫu cho toàn bộ phân hệ nghiệp vụ.','SYSTEM',0,'2026-11-12 19:34:06',NULL,NULL,NULL,NULL,NULL),(2,264,'Công việc CSKH mới: TASK36445338','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Đức Minh · Mã công việc: TASK36445338 · Hạn: 2026-11-11.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=16',2,'NORMAL',NULL,16),(3,6,'Công việc CSKH mới: TASK36445339','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK36445339 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=17',1,'NORMAL',NULL,17),(4,161,'Công việc CSKH mới: TASK36445339','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK36445339 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=17',1,'NORMAL',NULL,17),(5,262,'Công việc CSKH mới: TASK36445339','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK36445339 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=17',1,'NORMAL',NULL,17),(6,6,'Công việc CSKH mới: TASK36445340','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK36445340 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=18',1,'NORMAL',NULL,18),(7,161,'Công việc CSKH mới: TASK36445340','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK36445340 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=18',1,'NORMAL',NULL,18),(8,262,'Công việc CSKH mới: TASK36445340','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK36445340 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=18',1,'NORMAL',NULL,18),(9,6,'Công việc CSKH mới: TASK36445341','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bệnh nhân mẫu 1 · Mã công việc: TASK36445341 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=19',1,'NORMAL',NULL,19),(10,161,'Công việc CSKH mới: TASK36445341','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bệnh nhân mẫu 1 · Mã công việc: TASK36445341 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=19',1,'NORMAL',NULL,19),(11,262,'Công việc CSKH mới: TASK36445341','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bệnh nhân mẫu 1 · Mã công việc: TASK36445341 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=19',1,'NORMAL',NULL,19),(12,6,'Công việc CSKH mới: TASK36445342','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK36445342 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=20',1,'NORMAL',NULL,20),(13,161,'Công việc CSKH mới: TASK36445342','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK36445342 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=20',1,'NORMAL',NULL,20),(14,262,'Công việc CSKH mới: TASK36445342','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK36445342 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=20',1,'NORMAL',NULL,20),(15,6,'Công việc CSKH mới: TASK36445343','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Quang Huy · Mã công việc: TASK36445343 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=21',1,'NORMAL',NULL,21),(16,161,'Công việc CSKH mới: TASK36445343','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Quang Huy · Mã công việc: TASK36445343 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=21',1,'NORMAL',NULL,21),(17,262,'Công việc CSKH mới: TASK36445343','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Quang Huy · Mã công việc: TASK36445343 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=21',1,'NORMAL',NULL,21),(18,6,'Công việc CSKH mới: TASK36445344','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Quang Huy · Mã công việc: TASK36445344 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=22',1,'NORMAL',NULL,22),(19,161,'Công việc CSKH mới: TASK36445344','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Quang Huy · Mã công việc: TASK36445344 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=22',1,'NORMAL',NULL,22),(20,262,'Công việc CSKH mới: TASK36445344','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Quang Huy · Mã công việc: TASK36445344 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=22',1,'NORMAL',NULL,22),(21,6,'Công việc CSKH mới: TASK36445345','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK36445345 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=23',1,'NORMAL',NULL,23),(22,161,'Công việc CSKH mới: TASK36445345','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK36445345 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=23',1,'NORMAL',NULL,23),(23,262,'Công việc CSKH mới: TASK36445345','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK36445345 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=23',1,'NORMAL',NULL,23),(24,6,'Công việc CSKH mới: TASK36445346','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Phạm Quốc Bảo · Mã công việc: TASK36445346 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=24',1,'NORMAL',NULL,24),(25,161,'Công việc CSKH mới: TASK36445346','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Phạm Quốc Bảo · Mã công việc: TASK36445346 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=24',1,'NORMAL',NULL,24),(26,262,'Công việc CSKH mới: TASK36445346','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Phạm Quốc Bảo · Mã công việc: TASK36445346 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=24',1,'NORMAL',NULL,24),(27,6,'Công việc CSKH mới: TASK36445347','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK36445347 · Hạn: 2026-11-16.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=25',1,'NORMAL',NULL,25),(28,161,'Công việc CSKH mới: TASK36445347','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK36445347 · Hạn: 2026-11-16.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=25',1,'NORMAL',NULL,25),(29,262,'Công việc CSKH mới: TASK36445347','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK36445347 · Hạn: 2026-11-16.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=25',1,'NORMAL',NULL,25),(30,6,'Công việc CSKH mới: TASK36445348','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK36445348 · Hạn: 2026-11-22.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=26',1,'NORMAL',NULL,26),(31,161,'Công việc CSKH mới: TASK36445348','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK36445348 · Hạn: 2026-11-22.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=26',1,'NORMAL',NULL,26),(32,262,'Công việc CSKH mới: TASK36445348','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK36445348 · Hạn: 2026-11-22.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=26',1,'NORMAL',NULL,26),(33,6,'Công việc CSKH mới: TASK36445349','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bệnh nhân mẫu 1 · Mã công việc: TASK36445349 · Hạn: 2026-11-22.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=27',1,'NORMAL',NULL,27),(34,161,'Công việc CSKH mới: TASK36445349','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bệnh nhân mẫu 1 · Mã công việc: TASK36445349 · Hạn: 2026-11-22.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=27',1,'NORMAL',NULL,27),(35,262,'Công việc CSKH mới: TASK36445349','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bệnh nhân mẫu 1 · Mã công việc: TASK36445349 · Hạn: 2026-11-22.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=27',1,'NORMAL',NULL,27),(36,6,'Công việc CSKH mới: TASK36445350','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Quang Huy · Mã công việc: TASK36445350 · Hạn: 2026-11-11.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=28',1,'NORMAL',NULL,28),(37,161,'Công việc CSKH mới: TASK36445350','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Quang Huy · Mã công việc: TASK36445350 · Hạn: 2026-11-11.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=28',1,'NORMAL',NULL,28),(38,262,'Công việc CSKH mới: TASK36445350','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Quang Huy · Mã công việc: TASK36445350 · Hạn: 2026-11-11.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=28',1,'NORMAL',NULL,28),(39,6,'Công việc CSKH mới: TASK36445351','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Quang Huy · Mã công việc: TASK36445351 · Hạn: 2026-11-09.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=29',1,'NORMAL',NULL,29),(40,161,'Công việc CSKH mới: TASK36445351','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Quang Huy · Mã công việc: TASK36445351 · Hạn: 2026-11-09.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=29',1,'NORMAL',NULL,29),(41,262,'Công việc CSKH mới: TASK36445351','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Quang Huy · Mã công việc: TASK36445351 · Hạn: 2026-11-09.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=29',1,'NORMAL',NULL,29),(42,6,'Công việc CSKH mới: TASK36445352','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK36445352 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=30',1,'NORMAL',NULL,30),(43,161,'Công việc CSKH mới: TASK36445352','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK36445352 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=30',1,'NORMAL',NULL,30),(44,262,'Công việc CSKH mới: TASK36445352','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK36445352 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=30',1,'NORMAL',NULL,30),(45,6,'Công việc CSKH mới: TASK36445353','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK36445353 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=31',1,'NORMAL',NULL,31),(46,161,'Công việc CSKH mới: TASK36445353','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK36445353 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=31',1,'NORMAL',NULL,31),(47,262,'Công việc CSKH mới: TASK36445353','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK36445353 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=31',1,'NORMAL',NULL,31),(48,6,'Công việc CSKH mới: TASK36445354','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK36445354 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=32',1,'NORMAL',NULL,32),(49,161,'Công việc CSKH mới: TASK36445354','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK36445354 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=32',1,'NORMAL',NULL,32),(50,262,'Công việc CSKH mới: TASK36445354','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK36445354 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=32',1,'NORMAL',NULL,32),(51,6,'Công việc CSKH mới: TASK36445355','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK36445355 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=33',1,'NORMAL',NULL,33),(52,161,'Công việc CSKH mới: TASK36445355','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK36445355 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=33',1,'NORMAL',NULL,33),(53,262,'Công việc CSKH mới: TASK36445355','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK36445355 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=33',1,'NORMAL',NULL,33),(54,6,'Công việc CSKH mới: TASK36445356','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Quang Huy · Mã công việc: TASK36445356 · Hạn: 2026-11-01.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=34',1,'NORMAL',NULL,34),(55,161,'Công việc CSKH mới: TASK36445356','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Quang Huy · Mã công việc: TASK36445356 · Hạn: 2026-11-01.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=34',1,'NORMAL',NULL,34),(56,262,'Công việc CSKH mới: TASK36445356','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Quang Huy · Mã công việc: TASK36445356 · Hạn: 2026-11-01.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=34',1,'NORMAL',NULL,34),(57,6,'Công việc CSKH mới: TASK36445357','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Em Lỡ Hẹn · Mã công việc: TASK36445357 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=35',1,'NORMAL',NULL,35),(58,161,'Công việc CSKH mới: TASK36445357','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Em Lỡ Hẹn · Mã công việc: TASK36445357 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=35',1,'NORMAL',NULL,35),(59,262,'Công việc CSKH mới: TASK36445357','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Em Lỡ Hẹn · Mã công việc: TASK36445357 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=35',1,'NORMAL',NULL,35),(60,6,'Công việc CSKH mới: TASK36445358','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bình Chờ Xác Nhận · Mã công việc: TASK36445358 · Hạn: 2026-10-27.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=36',1,'NORMAL',NULL,36),(61,161,'Công việc CSKH mới: TASK36445358','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bình Chờ Xác Nhận · Mã công việc: TASK36445358 · Hạn: 2026-10-27.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=36',1,'NORMAL',NULL,36),(62,262,'Công việc CSKH mới: TASK36445358','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bình Chờ Xác Nhận · Mã công việc: TASK36445358 · Hạn: 2026-10-27.','CUSTOMER_CARE',0,'2026-11-14 13:08:26','/customer-care?taskId=36',1,'NORMAL',NULL,36),(63,7,'Công việc CSKH mới: TASK48980618','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK48980618 · Hạn: 2026-11-13.','CUSTOMER_CARE',0,'2026-11-14 16:39:43','/customer-care?taskId=37',498,'NORMAL',NULL,37),(64,6,'Công việc CSKH mới: TASK48980619','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK48980619 · Hạn: 2026-11-13.','CUSTOMER_CARE',0,'2026-11-14 16:41:00','/customer-care?taskId=38',1,'NORMAL',NULL,38),(65,161,'Công việc CSKH mới: TASK48980619','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK48980619 · Hạn: 2026-11-13.','CUSTOMER_CARE',0,'2026-11-14 16:41:00','/customer-care?taskId=38',1,'NORMAL',NULL,38),(66,262,'Công việc CSKH mới: TASK48980619','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK48980619 · Hạn: 2026-11-13.','CUSTOMER_CARE',0,'2026-11-14 16:41:00','/customer-care?taskId=38',1,'NORMAL',NULL,38),(67,6,'Công việc CSKH mới: TASK59881488','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: hạnh phạm · Mã công việc: TASK59881488 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-14 19:46:53','/customer-care?taskId=39',1,'NORMAL',NULL,39),(68,161,'Công việc CSKH mới: TASK59881488','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: hạnh phạm · Mã công việc: TASK59881488 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-14 19:46:53','/customer-care?taskId=39',1,'NORMAL',NULL,39),(69,262,'Công việc CSKH mới: TASK59881488','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: hạnh phạm · Mã công việc: TASK59881488 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-14 19:46:53','/customer-care?taskId=39',1,'NORMAL',NULL,39),(70,6,'Công việc CSKH mới: TASK35558173','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK35558173 · Hạn: 2026-11-16.','CUSTOMER_CARE',0,'2026-11-16 20:29:41','/customer-care?taskId=40',1,'NORMAL',NULL,40),(71,161,'Công việc CSKH mới: TASK35558173','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK35558173 · Hạn: 2026-11-16.','CUSTOMER_CARE',0,'2026-11-16 20:29:41','/customer-care?taskId=40',1,'NORMAL',NULL,40),(72,262,'Công việc CSKH mới: TASK35558173','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK35558173 · Hạn: 2026-11-16.','CUSTOMER_CARE',0,'2026-11-16 20:29:41','/customer-care?taskId=40',1,'NORMAL',NULL,40),(73,7,'Công việc CSKH mới: TASK40537997','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Đức Minh · Mã công việc: TASK40537997 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 09:11:01','/customer-care?taskId=41',498,'NORMAL',NULL,41),(74,7,'Công việc CSKH mới: TASK40537998','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Lê Hoàng Phương Thảo · Mã công việc: TASK40537998 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 09:11:14','/customer-care?taskId=42',498,'NORMAL',NULL,42),(75,6,'Công việc CSKH mới: TASK52496792','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Chi Trùng Tên · Mã công việc: TASK52496792 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 12:33:44','/customer-care?taskId=43',1,'NORMAL',NULL,43),(76,161,'Công việc CSKH mới: TASK52496792','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Chi Trùng Tên · Mã công việc: TASK52496792 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 12:33:44','/customer-care?taskId=43',1,'NORMAL',NULL,43),(77,262,'Công việc CSKH mới: TASK52496792','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Chi Trùng Tên · Mã công việc: TASK52496792 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 12:33:44','/customer-care?taskId=43',1,'NORMAL',NULL,43),(78,6,'Công việc CSKH mới: TASK52496793','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Giang Hẹn Ngày Mai · Mã công việc: TASK52496793 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 12:36:36','/customer-care?taskId=44',1,'NORMAL',NULL,44),(79,161,'Công việc CSKH mới: TASK52496793','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Giang Hẹn Ngày Mai · Mã công việc: TASK52496793 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 12:36:36','/customer-care?taskId=44',1,'NORMAL',NULL,44),(80,262,'Công việc CSKH mới: TASK52496793','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Giang Hẹn Ngày Mai · Mã công việc: TASK52496793 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 12:36:36','/customer-care?taskId=44',1,'NORMAL',NULL,44),(81,6,'Công việc CSKH mới: TASK52496794','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Chi Trùng Tên · Mã công việc: TASK52496794 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-20 12:38:47','/customer-care?taskId=45',1,'NORMAL',NULL,45),(82,161,'Công việc CSKH mới: TASK52496794','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Chi Trùng Tên · Mã công việc: TASK52496794 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-20 12:38:47','/customer-care?taskId=45',1,'NORMAL',NULL,45),(83,262,'Công việc CSKH mới: TASK52496794','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Chi Trùng Tên · Mã công việc: TASK52496794 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-20 12:38:47','/customer-care?taskId=45',1,'NORMAL',NULL,45),(84,6,'Công việc CSKH mới: TASK56827379','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Đức Minh · Mã công việc: TASK56827379 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 13:41:42','/customer-care?taskId=46',1,'NORMAL',NULL,46),(85,161,'Công việc CSKH mới: TASK56827379','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Đức Minh · Mã công việc: TASK56827379 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 13:41:42','/customer-care?taskId=46',1,'NORMAL',NULL,46),(86,262,'Công việc CSKH mới: TASK56827379','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Đức Minh · Mã công việc: TASK56827379 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 13:41:42','/customer-care?taskId=46',1,'NORMAL',NULL,46),(87,6,'Công việc CSKH mới: TASK56827380','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Chi Trùng Tên · Mã công việc: TASK56827380 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 13:42:11','/customer-care?taskId=47',1,'NORMAL',NULL,47),(88,161,'Công việc CSKH mới: TASK56827380','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Chi Trùng Tên · Mã công việc: TASK56827380 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 13:42:11','/customer-care?taskId=47',1,'NORMAL',NULL,47),(89,262,'Công việc CSKH mới: TASK56827380','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Chi Trùng Tên · Mã công việc: TASK56827380 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 13:42:11','/customer-care?taskId=47',1,'NORMAL',NULL,47),(90,6,'Công việc CSKH mới: TASK56827381','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Chi Trùng Tên · Mã công việc: TASK56827381 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 13:42:48','/customer-care?taskId=48',1,'NORMAL',NULL,48),(91,161,'Công việc CSKH mới: TASK56827381','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Chi Trùng Tên · Mã công việc: TASK56827381 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 13:42:48','/customer-care?taskId=48',1,'NORMAL',NULL,48),(92,262,'Công việc CSKH mới: TASK56827381','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Chi Trùng Tên · Mã công việc: TASK56827381 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 13:42:48','/customer-care?taskId=48',1,'NORMAL',NULL,48),(93,6,'Công việc CSKH mới: TASK56827382','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK56827382 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 13:46:28','/customer-care?taskId=49',1,'NORMAL',NULL,49),(94,161,'Công việc CSKH mới: TASK56827382','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK56827382 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 13:46:28','/customer-care?taskId=49',1,'NORMAL',NULL,49),(95,262,'Công việc CSKH mới: TASK56827382','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK56827382 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 13:46:28','/customer-care?taskId=49',1,'NORMAL',NULL,49),(96,6,'Công việc CSKH mới: TASK56827383','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK56827383 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 13:46:28','/customer-care?taskId=50',1,'NORMAL',NULL,50),(97,161,'Công việc CSKH mới: TASK56827383','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK56827383 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 13:46:28','/customer-care?taskId=50',1,'NORMAL',NULL,50),(98,262,'Công việc CSKH mới: TASK56827383','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK56827383 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 13:46:28','/customer-care?taskId=50',1,'NORMAL',NULL,50),(99,6,'Công việc CSKH mới: TASK57917265','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bệnh nhân mẫu 1 · Mã công việc: TASK57917265 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 13:59:28','/customer-care?taskId=51',1,'NORMAL',NULL,51),(100,161,'Công việc CSKH mới: TASK57917265','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bệnh nhân mẫu 1 · Mã công việc: TASK57917265 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 13:59:28','/customer-care?taskId=51',1,'NORMAL',NULL,51),(101,262,'Công việc CSKH mới: TASK57917265','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bệnh nhân mẫu 1 · Mã công việc: TASK57917265 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 13:59:28','/customer-care?taskId=51',1,'NORMAL',NULL,51),(102,6,'Công việc CSKH mới: TASK57917266','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bình Chờ Xác Nhận · Mã công việc: TASK57917266 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 14:00:57','/customer-care?taskId=52',1,'NORMAL',NULL,52),(103,161,'Công việc CSKH mới: TASK57917266','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bình Chờ Xác Nhận · Mã công việc: TASK57917266 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 14:00:57','/customer-care?taskId=52',1,'NORMAL',NULL,52),(104,262,'Công việc CSKH mới: TASK57917266','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bình Chờ Xác Nhận · Mã công việc: TASK57917266 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 14:00:57','/customer-care?taskId=52',1,'NORMAL',NULL,52),(105,6,'Công việc CSKH mới: TASK57917267','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK57917267 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 14:01:12','/customer-care?taskId=53',1,'NORMAL',NULL,53),(106,161,'Công việc CSKH mới: TASK57917267','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK57917267 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 14:01:12','/customer-care?taskId=53',1,'NORMAL',NULL,53),(107,262,'Công việc CSKH mới: TASK57917267','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK57917267 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 14:01:12','/customer-care?taskId=53',1,'NORMAL',NULL,53),(108,6,'Công việc CSKH mới: TASK57917268','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Giang Hẹn Ngày Mai · Mã công việc: TASK57917268 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-20 14:04:18','/customer-care?taskId=54',1,'NORMAL',NULL,54),(109,161,'Công việc CSKH mới: TASK57917268','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Giang Hẹn Ngày Mai · Mã công việc: TASK57917268 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-20 14:04:18','/customer-care?taskId=54',1,'NORMAL',NULL,54),(110,262,'Công việc CSKH mới: TASK57917268','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Giang Hẹn Ngày Mai · Mã công việc: TASK57917268 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-20 14:04:18','/customer-care?taskId=54',1,'NORMAL',NULL,54),(111,6,'Công việc CSKH mới: TASK57917269','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: hạnh phạm · Mã công việc: TASK57917269 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 14:07:36','/customer-care?taskId=55',1,'NORMAL',NULL,55),(112,161,'Công việc CSKH mới: TASK57917269','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: hạnh phạm · Mã công việc: TASK57917269 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 14:07:36','/customer-care?taskId=55',1,'NORMAL',NULL,55),(113,262,'Công việc CSKH mới: TASK57917269','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: hạnh phạm · Mã công việc: TASK57917269 · Hạn: 2026-11-19.','CUSTOMER_CARE',0,'2026-11-20 14:07:36','/customer-care?taskId=55',1,'NORMAL',NULL,55),(114,6,'Công việc CSKH mới: TASK92121812','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Đức Minh · Mã công việc: TASK92121812 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-20 23:29:00','/customer-care?taskId=56',1,'NORMAL',NULL,56),(115,161,'Công việc CSKH mới: TASK92121812','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Đức Minh · Mã công việc: TASK92121812 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-20 23:29:00','/customer-care?taskId=56',1,'NORMAL',NULL,56),(116,262,'Công việc CSKH mới: TASK92121812','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Đức Minh · Mã công việc: TASK92121812 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-20 23:29:00','/customer-care?taskId=56',1,'NORMAL',NULL,56),(117,6,'Công việc CSKH mới: TASK92121813','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Chi Trùng Tên · Mã công việc: TASK92121813 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-20 23:29:00','/customer-care?taskId=57',1,'NORMAL',NULL,57),(118,161,'Công việc CSKH mới: TASK92121813','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Chi Trùng Tên · Mã công việc: TASK92121813 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-20 23:29:00','/customer-care?taskId=57',1,'NORMAL',NULL,57),(119,262,'Công việc CSKH mới: TASK92121813','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Chi Trùng Tên · Mã công việc: TASK92121813 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-20 23:29:00','/customer-care?taskId=57',1,'NORMAL',NULL,57),(120,6,'Công việc CSKH mới: TASK92121814','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK92121814 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-20 23:29:00','/customer-care?taskId=58',1,'NORMAL',NULL,58),(121,161,'Công việc CSKH mới: TASK92121814','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK92121814 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-20 23:29:00','/customer-care?taskId=58',1,'NORMAL',NULL,58),(122,262,'Công việc CSKH mới: TASK92121814','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK92121814 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-20 23:29:00','/customer-care?taskId=58',1,'NORMAL',NULL,58),(123,6,'Công việc CSKH mới: TASK92121815','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK92121815 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-20 23:29:00','/customer-care?taskId=59',1,'NORMAL',NULL,59),(124,161,'Công việc CSKH mới: TASK92121815','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK92121815 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-20 23:29:00','/customer-care?taskId=59',1,'NORMAL',NULL,59),(125,262,'Công việc CSKH mới: TASK92121815','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Huy Hoang Quang · Mã công việc: TASK92121815 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-20 23:29:00','/customer-care?taskId=59',1,'NORMAL',NULL,59),(126,6,'Công việc CSKH mới: TASK48715330','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: patient1 · Mã công việc: TASK48715330 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-21 15:14:52','/customer-care?taskId=60',1,'NORMAL',NULL,60),(127,161,'Công việc CSKH mới: TASK48715330','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: patient1 · Mã công việc: TASK48715330 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-21 15:14:52','/customer-care?taskId=60',1,'NORMAL',NULL,60),(128,262,'Công việc CSKH mới: TASK48715330','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: patient1 · Mã công việc: TASK48715330 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-21 15:14:52','/customer-care?taskId=60',1,'NORMAL',NULL,60),(129,6,'Công việc CSKH mới: TASK48715331','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Đức Minh · Mã công việc: TASK48715331 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-21 15:15:09','/customer-care?taskId=61',1,'NORMAL',NULL,61),(130,161,'Công việc CSKH mới: TASK48715331','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Đức Minh · Mã công việc: TASK48715331 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-21 15:15:09','/customer-care?taskId=61',1,'NORMAL',NULL,61),(131,262,'Công việc CSKH mới: TASK48715331','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Đức Minh · Mã công việc: TASK48715331 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-21 15:15:09','/customer-care?taskId=61',1,'NORMAL',NULL,61),(132,6,'Công việc CSKH mới: TASK48715332','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK48715332 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-21 15:21:05','/customer-care?taskId=62',1,'NORMAL',NULL,62),(133,161,'Công việc CSKH mới: TASK48715332','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK48715332 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-21 15:21:05','/customer-care?taskId=62',1,'NORMAL',NULL,62),(134,262,'Công việc CSKH mới: TASK48715332','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK48715332 · Hạn: 2026-11-20.','CUSTOMER_CARE',0,'2026-11-21 15:21:05','/customer-care?taskId=62',1,'NORMAL',NULL,62),(135,6,'Công việc CSKH mới: TASK60862049','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: patient1 · Mã công việc: TASK60862049 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-22 08:11:19','/customer-care?taskId=63',1,'NORMAL',NULL,63),(136,161,'Công việc CSKH mới: TASK60862049','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: patient1 · Mã công việc: TASK60862049 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-22 08:11:19','/customer-care?taskId=63',1,'NORMAL',NULL,63),(137,262,'Công việc CSKH mới: TASK60862049','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: patient1 · Mã công việc: TASK60862049 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-22 08:11:19','/customer-care?taskId=63',1,'NORMAL',NULL,63),(138,6,'Công việc CSKH mới: TASK15760042','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: patient1 · Mã công việc: TASK15760042 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-22 10:10:15','/customer-care?taskId=64',1,'NORMAL',NULL,64),(139,161,'Công việc CSKH mới: TASK15760042','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: patient1 · Mã công việc: TASK15760042 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-22 10:10:15','/customer-care?taskId=64',1,'NORMAL',NULL,64),(140,262,'Công việc CSKH mới: TASK15760042','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: patient1 · Mã công việc: TASK15760042 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-22 10:10:15','/customer-care?taskId=64',1,'NORMAL',NULL,64),(141,6,'Công việc CSKH mới: TASK21187671','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Thu Hà · Mã công việc: TASK21187671 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-22 11:20:40','/customer-care?taskId=65',1,'NORMAL',NULL,65),(142,161,'Công việc CSKH mới: TASK21187671','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Thu Hà · Mã công việc: TASK21187671 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-22 11:20:40','/customer-care?taskId=65',1,'NORMAL',NULL,65),(143,262,'Công việc CSKH mới: TASK21187671','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Thu Hà · Mã công việc: TASK21187671 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-22 11:20:40','/customer-care?taskId=65',1,'NORMAL',NULL,65),(144,6,'Công việc CSKH mới: TASK21187672','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Phạm Quốc Bảo · Mã công việc: TASK21187672 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-22 11:22:20','/customer-care?taskId=66',1,'NORMAL',NULL,66),(145,161,'Công việc CSKH mới: TASK21187672','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Phạm Quốc Bảo · Mã công việc: TASK21187672 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-22 11:22:20','/customer-care?taskId=66',1,'NORMAL',NULL,66),(146,262,'Công việc CSKH mới: TASK21187672','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Phạm Quốc Bảo · Mã công việc: TASK21187672 · Hạn: 2026-11-21.','CUSTOMER_CARE',0,'2026-11-22 11:22:20','/customer-care?taskId=66',1,'NORMAL',NULL,66),(147,6,'Công việc CSKH mới: TASK38777703','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Thu Hà · Mã công việc: TASK38777703 · Hạn: 2026-11-22.','CUSTOMER_CARE',0,'2026-11-22 17:30:00','/customer-care?taskId=67',1,'NORMAL',NULL,67),(148,161,'Công việc CSKH mới: TASK38777703','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Thu Hà · Mã công việc: TASK38777703 · Hạn: 2026-11-22.','CUSTOMER_CARE',0,'2026-11-22 17:30:00','/customer-care?taskId=67',1,'NORMAL',NULL,67),(149,262,'Công việc CSKH mới: TASK38777703','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Thu Hà · Mã công việc: TASK38777703 · Hạn: 2026-11-22.','CUSTOMER_CARE',0,'2026-11-22 17:30:00','/customer-care?taskId=67',1,'NORMAL',NULL,67),(150,6,'Công việc CSKH mới: TASK38777704','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: patient1 · Mã công việc: TASK38777704 · Hạn: 2026-11-23.','CUSTOMER_CARE',0,'2026-11-23 09:45:19','/customer-care?taskId=68',1,'NORMAL',NULL,68),(151,161,'Công việc CSKH mới: TASK38777704','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: patient1 · Mã công việc: TASK38777704 · Hạn: 2026-11-23.','CUSTOMER_CARE',0,'2026-11-23 09:45:19','/customer-care?taskId=68',1,'NORMAL',NULL,68),(152,262,'Công việc CSKH mới: TASK38777704','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: patient1 · Mã công việc: TASK38777704 · Hạn: 2026-11-23.','CUSTOMER_CARE',0,'2026-11-23 09:45:19','/customer-care?taskId=68',1,'NORMAL',NULL,68),(153,6,'Công việc CSKH mới: TASK20348070','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bình Chờ Xác Nhận · Mã công việc: TASK20348070 · Hạn: 2026-11-24.','CUSTOMER_CARE',0,'2026-11-25 22:30:21','/customer-care?taskId=69',1,'NORMAL',NULL,69),(154,161,'Công việc CSKH mới: TASK20348070','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bình Chờ Xác Nhận · Mã công việc: TASK20348070 · Hạn: 2026-11-24.','CUSTOMER_CARE',0,'2026-11-25 22:30:21','/customer-care?taskId=69',1,'NORMAL',NULL,69),(155,262,'Công việc CSKH mới: TASK20348070','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bình Chờ Xác Nhận · Mã công việc: TASK20348070 · Hạn: 2026-11-24.','CUSTOMER_CARE',0,'2026-11-25 22:30:21','/customer-care?taskId=69',1,'NORMAL',NULL,69),(156,6,'Công việc CSKH mới: TASK20348071','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Chi Trùng Tên · Mã công việc: TASK20348071 · Hạn: 2026-11-24.','CUSTOMER_CARE',0,'2026-11-25 22:34:47','/customer-care?taskId=70',1,'NORMAL',NULL,70),(157,161,'Công việc CSKH mới: TASK20348071','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Chi Trùng Tên · Mã công việc: TASK20348071 · Hạn: 2026-11-24.','CUSTOMER_CARE',0,'2026-11-25 22:34:47','/customer-care?taskId=70',1,'NORMAL',NULL,70),(158,262,'Công việc CSKH mới: TASK20348071','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Chi Trùng Tên · Mã công việc: TASK20348071 · Hạn: 2026-11-24.','CUSTOMER_CARE',0,'2026-11-25 22:34:47','/customer-care?taskId=70',1,'NORMAL',NULL,70),(159,6,'Công việc CSKH mới: TASK20348072','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bình Chờ Xác Nhận · Mã công việc: TASK20348072 · Hạn: 2026-11-26.','CUSTOMER_CARE',0,'2026-11-25 23:03:47','/customer-care?taskId=71',1,'NORMAL',NULL,71),(160,161,'Công việc CSKH mới: TASK20348072','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bình Chờ Xác Nhận · Mã công việc: TASK20348072 · Hạn: 2026-11-26.','CUSTOMER_CARE',0,'2026-11-25 23:03:47','/customer-care?taskId=71',1,'NORMAL',NULL,71),(161,262,'Công việc CSKH mới: TASK20348072','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Bình Chờ Xác Nhận · Mã công việc: TASK20348072 · Hạn: 2026-11-26.','CUSTOMER_CARE',0,'2026-11-25 23:03:47','/customer-care?taskId=71',1,'NORMAL',NULL,71),(162,6,'Công việc CSKH mới: TASK64950384','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Quang Huy · Mã công việc: TASK64950384 · Hạn: 2026-11-25.','CUSTOMER_CARE',0,'2026-11-26 10:53:43','/customer-care?taskId=72',1,'NORMAL',NULL,72),(163,161,'Công việc CSKH mới: TASK64950384','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Quang Huy · Mã công việc: TASK64950384 · Hạn: 2026-11-25.','CUSTOMER_CARE',0,'2026-11-26 10:53:43','/customer-care?taskId=72',1,'NORMAL',NULL,72),(164,262,'Công việc CSKH mới: TASK64950384','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Quang Huy · Mã công việc: TASK64950384 · Hạn: 2026-11-25.','CUSTOMER_CARE',0,'2026-11-26 10:53:43','/customer-care?taskId=72',1,'NORMAL',NULL,72),(165,6,'Công việc CSKH mới: TASK87640592','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: hạnh phạm · Mã công việc: TASK87640592 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-27 20:55:02','/customer-care?taskId=73',1,'NORMAL',NULL,73),(166,161,'Công việc CSKH mới: TASK87640592','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: hạnh phạm · Mã công việc: TASK87640592 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-27 20:55:02','/customer-care?taskId=73',1,'NORMAL',NULL,73),(167,262,'Công việc CSKH mới: TASK87640592','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: hạnh phạm · Mã công việc: TASK87640592 · Hạn: 2026-11-14.','CUSTOMER_CARE',0,'2026-11-27 20:55:02','/customer-care?taskId=73',1,'NORMAL',NULL,73),(168,6,'Công việc CSKH mới: TASK87640593','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Phạm Quốc Bảo · Mã công việc: TASK87640593 · Hạn: 2026-11-26.','CUSTOMER_CARE',0,'2026-11-27 20:55:02','/customer-care?taskId=74',1,'NORMAL',NULL,74),(169,161,'Công việc CSKH mới: TASK87640593','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Phạm Quốc Bảo · Mã công việc: TASK87640593 · Hạn: 2026-11-26.','CUSTOMER_CARE',0,'2026-11-27 20:55:02','/customer-care?taskId=74',1,'NORMAL',NULL,74),(170,262,'Công việc CSKH mới: TASK87640593','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Phạm Quốc Bảo · Mã công việc: TASK87640593 · Hạn: 2026-11-26.','CUSTOMER_CARE',0,'2026-11-27 20:55:02','/customer-care?taskId=74',1,'NORMAL',NULL,74),(171,6,'Công việc CSKH mới: TASK56732400','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK56732400 · Hạn: 2026-11-27.','CUSTOMER_CARE',0,'2026-11-28 16:06:30','/customer-care?taskId=75',1,'NORMAL',NULL,75),(172,161,'Công việc CSKH mới: TASK56732400','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK56732400 · Hạn: 2026-11-27.','CUSTOMER_CARE',0,'2026-11-28 16:06:30','/customer-care?taskId=75',1,'NORMAL',NULL,75),(173,262,'Công việc CSKH mới: TASK56732400','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Huy · Mã công việc: TASK56732400 · Hạn: 2026-11-27.','CUSTOMER_CARE',0,'2026-11-28 16:06:30','/customer-care?taskId=75',1,'NORMAL',NULL,75),(174,285,'Công việc CSKH mới: TASK56732401','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Nguyễn Hoàng Minh · Mã công việc: TASK56732401 · Hạn: 2026-11-29.','CUSTOMER_CARE',0,'2026-11-28 16:30:41','/customer-care?taskId=76',499,'NORMAL',NULL,76),(175,285,'Công việc CSKH mới: TASK56732402','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Thị Thu Hà · Mã công việc: TASK56732402 · Hạn: 2026-11-29.','CUSTOMER_CARE',0,'2026-11-28 16:30:41','/customer-care?taskId=77',499,'NORMAL',NULL,77),(176,285,'Công việc CSKH mới: TASK56732403','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Phạm Quốc Bảo · Mã công việc: TASK56732403 · Hạn: 2026-11-29.','CUSTOMER_CARE',0,'2026-11-28 16:30:41','/customer-care?taskId=78',499,'NORMAL',NULL,78),(177,285,'Công việc CSKH mới: TASK56732404','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Lê Thị Ngọc Ánh · Mã công việc: TASK56732404 · Hạn: 2026-11-29.','CUSTOMER_CARE',0,'2026-11-28 16:30:42','/customer-care?taskId=79',499,'NORMAL',NULL,79),(178,285,'Công việc CSKH mới: TASK56732405','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Đỗ Văn Hùng · Mã công việc: TASK56732405 · Hạn: 2026-11-29.','CUSTOMER_CARE',0,'2026-11-28 16:30:42','/customer-care?taskId=80',499,'NORMAL',NULL,80),(179,285,'Công việc CSKH mới: TASK56732406','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Hoàng Gia Huy · Mã công việc: TASK56732406 · Hạn: 2026-11-27.','CUSTOMER_CARE',0,'2026-11-28 17:01:21','/customer-care?taskId=81',499,'NORMAL',NULL,81),(180,6,'Công việc CSKH mới: TASK61342847','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Đức Minh · Mã công việc: TASK61342847 · Hạn: 2026-11-27.','CUSTOMER_CARE',0,'2026-11-28 17:44:10','/customer-care?taskId=82',1,'NORMAL',NULL,82),(181,161,'Công việc CSKH mới: TASK61342847','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Đức Minh · Mã công việc: TASK61342847 · Hạn: 2026-11-27.','CUSTOMER_CARE',0,'2026-11-28 17:44:10','/customer-care?taskId=82',1,'NORMAL',NULL,82),(182,262,'Công việc CSKH mới: TASK61342847','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Trần Đức Minh · Mã công việc: TASK61342847 · Hạn: 2026-11-27.','CUSTOMER_CARE',0,'2026-11-28 17:44:10','/customer-care?taskId=82',1,'NORMAL',NULL,82),(183,6,'Công việc CSKH mới: TASK61342848','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Đỗ Văn Hùng · Mã công việc: TASK61342848 · Hạn: 2026-11-27.','CUSTOMER_CARE',0,'2026-11-28 17:59:44','/customer-care?taskId=83',1,'NORMAL',NULL,83),(184,161,'Công việc CSKH mới: TASK61342848','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Đỗ Văn Hùng · Mã công việc: TASK61342848 · Hạn: 2026-11-27.','CUSTOMER_CARE',0,'2026-11-28 17:59:44','/customer-care?taskId=83',1,'NORMAL',NULL,83),(185,262,'Công việc CSKH mới: TASK61342848','Bạn có công việc chăm sóc khách hàng mới cần xử lý. Bệnh nhân: Đỗ Văn Hùng · Mã công việc: TASK61342848 · Hạn: 2026-11-27.','CUSTOMER_CARE',0,'2026-11-28 17:59:44','/customer-care?taskId=83',1,'NORMAL',NULL,83);
/*!40000 ALTER TABLE `system_notifications` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `tax_policies`
--

DROP TABLE IF EXISTS `tax_policies`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tax_policies` (
  `policy_id` bigint NOT NULL AUTO_INCREMENT,
  `casual_tax_rate` decimal(5,2) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `dependent_relief` decimal(15,2) NOT NULL,
  `effective_from` date NOT NULL,
  `effective_to` date DEFAULT NULL,
  `insurance_employee_rate` decimal(5,2) NOT NULL,
  `insurance_employer_rate` decimal(5,2) NOT NULL,
  `is_active` bit(1) NOT NULL,
  `legal_reference` varchar(255) NOT NULL,
  `non_resident_tax_rate` decimal(5,2) NOT NULL,
  `personal_relief` decimal(15,2) NOT NULL,
  `policy_code` varchar(50) NOT NULL,
  `policy_name` varchar(150) NOT NULL,
  `progressive_schedule` varchar(30) NOT NULL,
  PRIMARY KEY (`policy_id`),
  UNIQUE KEY `uk_tax_policy_code` (`policy_code`),
  KEY `idx_tp_dates` (`effective_from`,`effective_to`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `tax_policies`
--

LOCK TABLES `tax_policies` WRITE;
/*!40000 ALTER TABLE `tax_policies` DISABLE KEYS */;
INSERT INTO `tax_policies` VALUES (1,10.00,'2026-11-12 19:34:05.000000',4400000.00,'2026-01-01',NULL,10.50,21.50,_binary '','Nghị quyết 954/2020/UBTVQH14 & Luật BHXH',20.00,11000000.00,'VN_PIT_2026','Biểu thuế TNCN lũy tiến & BHXH 2026','');
/*!40000 ALTER TABLE `tax_policies` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `token`
--

DROP TABLE IF EXISTS `token`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `token` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `token` varchar(255) NOT NULL,
  `expiry_date` datetime NOT NULL,
  `user_id` bigint NOT NULL,
  `token_type` enum('OTP','REFRESH','RESET_PASSWORD') NOT NULL DEFAULT 'OTP',
  `is_used` tinyint(1) NOT NULL DEFAULT '0',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_token_user` (`user_id`),
  CONSTRAINT `fk_token_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=492 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Mã OTP và token xác thực tài khoản';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `token`
--

LOCK TABLES `token` WRITE;
/*!40000 ALTER TABLE `token` DISABLE KEYS */;
INSERT INTO `token` VALUES (1,'518458','2026-10-21 13:40:13',1,'OTP',0,'2026-10-21 13:35:13'),(2,'603587','2026-10-21 13:40:13',1,'OTP',0,'2026-10-21 13:35:13'),(3,'a02c41f1-5072-4ba9-b7ef-7d65c80a2d6f','2026-11-02 20:57:20',4,'REFRESH',1,'2026-11-01 20:57:20'),(4,'5248de3c-83ff-4e7c-b257-f371b764262b','2026-11-02 22:14:00',4,'REFRESH',1,'2026-11-01 22:14:00'),(5,'77bf21f2-c285-4a54-9abd-b6d1da8c0b81','2026-11-03 15:02:26',4,'REFRESH',1,'2026-11-02 15:02:26'),(6,'1d806c6e-cc46-4fed-bfea-846489c1cb52','2026-11-03 15:57:13',4,'REFRESH',1,'2026-11-02 15:57:13'),(7,'56407021-d009-4530-9749-375e92d0cb62','2026-11-03 17:28:50',4,'REFRESH',1,'2026-11-02 17:28:50'),(8,'19e39faf-f69d-4feb-80f2-135ee1bddce5','2026-11-03 19:05:41',4,'REFRESH',1,'2026-11-02 19:05:41'),(9,'741421','2026-11-02 19:29:33',203,'OTP',1,'2026-11-02 19:24:33'),(10,'30ad7569-5710-46f2-9184-194c009300ed','2026-11-03 19:25:11',203,'REFRESH',1,'2026-11-02 19:25:11'),(11,'ced11357-7c73-45f2-bfdc-e0ce1342f9c4','2026-11-03 19:27:50',4,'REFRESH',1,'2026-11-02 19:27:50'),(12,'78ca46db-462b-497b-9a4c-f06d0d68a71c','2026-11-03 19:28:22',4,'REFRESH',1,'2026-11-02 19:28:22'),(13,'91d4c995-7a32-41c4-a2b2-b90a683cabf3','2026-11-03 19:31:27',7,'REFRESH',1,'2026-11-02 19:31:27'),(14,'e02d0128-98fa-440e-a20b-b8575628178c','2026-11-03 19:32:00',4,'REFRESH',1,'2026-11-02 19:32:00'),(15,'730c5980-bfe8-4d5b-b5be-bebc849e2adb','2026-11-03 19:42:36',203,'REFRESH',1,'2026-11-02 19:42:36'),(16,'07700d44-e29c-49f8-9bb4-d1716550d208','2026-11-03 20:20:54',4,'REFRESH',1,'2026-11-02 20:20:54'),(17,'1c5a30e6-d6fb-425f-98e4-51354be6b9ca','2026-11-03 20:27:04',4,'REFRESH',1,'2026-11-02 20:27:04'),(18,'dff7e8c3-cf7f-4415-9945-a3ab0ffbb0bd','2026-11-03 21:24:53',4,'REFRESH',1,'2026-11-02 21:24:53'),(19,'b3543f58-1f05-404f-aff5-db2177150de7','2026-11-03 21:25:55',4,'REFRESH',1,'2026-11-02 21:25:55'),(20,'5f89be06-9658-40be-92b2-32a9d7b7e08d','2026-11-03 21:28:29',4,'REFRESH',1,'2026-11-02 21:28:29'),(21,'a0f08151-a60f-48d4-aabe-005258168388','2026-11-03 21:31:32',4,'REFRESH',1,'2026-11-02 21:31:32'),(22,'e7746405-7da1-4001-9b87-41b1c8fcad22','2026-11-03 21:34:27',4,'REFRESH',1,'2026-11-02 21:34:27'),(23,'797a2c41-ecdb-4212-8e4c-d4b926ca22e6','2026-11-03 21:41:20',4,'REFRESH',1,'2026-11-02 21:41:20'),(24,'456a827b-a00e-4756-9c2a-64d8f0825055','2026-11-03 21:50:16',4,'REFRESH',1,'2026-11-02 21:50:16'),(25,'13e2f3a8-a9d3-447e-86e0-89a4b2a78ae4','2026-11-03 21:55:02',4,'REFRESH',1,'2026-11-02 21:55:02'),(26,'2277fbee-82c1-4bd2-a810-57069bd933e4','2026-11-03 21:56:47',4,'REFRESH',1,'2026-11-02 21:56:47'),(27,'a151a239-fde6-48f3-b21c-403334df2d42','2026-11-03 22:00:37',4,'REFRESH',1,'2026-11-02 22:00:37'),(28,'5f221ed4-7039-4ea5-b8e9-9950833c86b8','2026-11-03 22:10:40',4,'REFRESH',1,'2026-11-02 22:10:40'),(29,'0647fb72-f06f-4812-ba5e-4c55b6e7bd67','2026-11-03 22:13:45',7,'REFRESH',1,'2026-11-02 22:13:45'),(30,'27c6962c-db8a-46f0-8a94-0fd628fc4995','2026-11-03 22:41:41',4,'REFRESH',1,'2026-11-02 22:41:41'),(31,'8c60ec06-2206-4503-97fd-e366232e62ca','2026-11-03 22:49:55',203,'REFRESH',1,'2026-11-02 22:49:55'),(32,'69217fb6-7648-4e88-acd2-a870fadc6efe','2026-11-03 23:18:28',4,'REFRESH',1,'2026-11-02 23:18:28'),(33,'94e31b37-f433-43b3-a6c0-9e4badd2ca96','2026-11-04 00:03:20',4,'REFRESH',1,'2026-11-03 00:03:20'),(34,'c5703234-6cb3-4a69-bb93-3e38e1b595e0','2026-11-04 00:24:26',4,'REFRESH',1,'2026-11-03 00:24:26'),(35,'f35e818d-a795-4f2d-bd7f-69c55be624c3','2026-11-04 16:51:57',4,'REFRESH',1,'2026-11-03 16:51:57'),(36,'991fd520-df20-4d9a-b4f3-d6abbef4e191','2026-11-04 17:42:58',4,'REFRESH',1,'2026-11-03 17:42:58'),(37,'45ee2fef-424b-47f7-a480-b69f144628dc','2026-11-04 17:55:13',7,'REFRESH',1,'2026-11-03 17:55:13'),(38,'4c14062e-4d00-48f5-b092-a9a637806bf9','2026-11-04 19:53:12',4,'REFRESH',1,'2026-11-03 19:53:12'),(39,'383147ce-20c3-4224-a321-1be54e0dde2d','2026-11-04 20:00:20',4,'REFRESH',1,'2026-11-03 20:00:20'),(40,'976c847f-fb21-417d-9af4-772ebb7030cd','2026-11-04 23:44:19',4,'REFRESH',1,'2026-11-03 23:44:19'),(41,'d6cfb7b7-d2aa-4393-b94e-bdeb670b874b','2026-11-05 18:35:00',4,'REFRESH',1,'2026-11-04 18:35:00'),(42,'b2cafa51-9e06-4c77-aa1a-4b8d95ff1abe','2026-11-05 18:53:09',4,'REFRESH',1,'2026-11-04 18:53:09'),(43,'97d152be-98fa-40df-bb3b-239c2a9aff0b','2026-11-05 19:02:19',4,'REFRESH',1,'2026-11-04 19:02:19'),(44,'f6ef6024-046d-4f56-8894-d6742bf069a8','2026-11-05 19:11:22',4,'REFRESH',1,'2026-11-04 19:11:22'),(45,'8d04b56f-5aaa-40b1-8dc3-d226ea28ad4e','2026-11-05 19:18:56',4,'REFRESH',1,'2026-11-04 19:18:56'),(46,'30a46e73-da37-45a1-8971-32f352cc10ff','2026-11-05 19:40:06',4,'REFRESH',1,'2026-11-04 19:40:06'),(47,'ab3348d1-a371-498a-b428-e4fe7c44d7d3','2026-11-05 19:51:51',4,'REFRESH',1,'2026-11-04 19:51:51'),(48,'9d6e5c1e-0df5-4c59-9494-0d1a91188976','2026-11-05 20:20:35',4,'REFRESH',1,'2026-11-04 20:20:35'),(49,'8d0e3507-e90d-48e4-a003-80a901d6d59a','2026-11-05 20:51:39',4,'REFRESH',1,'2026-11-04 20:51:39'),(50,'819eacf5-2bb3-4567-bc43-b9d77b841b39','2026-11-05 21:44:23',4,'REFRESH',1,'2026-11-04 21:44:23'),(51,'750bb10d-6806-48ba-9ba9-66e5edc4a692','2026-11-05 22:14:52',4,'REFRESH',1,'2026-11-04 22:14:52'),(52,'6375db1b-5989-4b3d-8791-66e0d92e93fd','2026-11-05 22:41:08',4,'REFRESH',1,'2026-11-04 22:41:08'),(53,'c335568f-a949-48bb-8b54-3cea2dd9e428','2026-11-05 23:49:42',4,'REFRESH',1,'2026-11-04 23:49:42'),(54,'46365c23-d3f2-464d-96d5-bc97b46f5e26','2026-11-05 23:53:35',4,'REFRESH',1,'2026-11-04 23:53:35'),(55,'61d61dad-47d1-4183-ad8b-999153f6a34e','2026-11-06 00:15:47',4,'REFRESH',1,'2026-11-05 00:15:47'),(56,'d1a30f69-c8a1-4de4-8870-9591708228c7','2026-11-06 01:58:13',4,'REFRESH',1,'2026-11-05 01:58:13'),(57,'a1aa7311-41d8-4d2e-8cbd-4dc247a5e307','2026-11-06 01:59:03',4,'REFRESH',1,'2026-11-05 01:59:03'),(58,'b9b512e7-73be-4f45-8f3a-eadd34b06f89','2026-11-06 02:00:34',4,'REFRESH',1,'2026-11-05 02:00:34'),(59,'00dedc7f-5f62-448a-883c-70ce4fcd8e8f','2026-11-06 10:11:03',4,'REFRESH',1,'2026-11-05 10:11:03'),(60,'d6c3c6a0-cd86-43cb-86e0-46c1f7fcaea7','2026-11-06 10:24:05',4,'REFRESH',1,'2026-11-05 10:24:05'),(61,'7169432a-c076-4c2d-8266-158af878aaaa','2026-11-06 11:15:52',4,'REFRESH',1,'2026-11-05 11:15:52'),(62,'a9230b8f-7e7f-40c2-9590-10b852094eab','2026-11-06 11:28:50',4,'REFRESH',1,'2026-11-05 11:28:50'),(63,'7b47cc1b-c39d-45ef-ac7d-648bdb53e643','2026-11-06 13:07:08',4,'REFRESH',1,'2026-11-05 13:07:08'),(64,'e2e7e713-4339-472c-be7f-063323f16419','2026-11-06 13:22:34',4,'REFRESH',1,'2026-11-05 13:22:34'),(65,'8e0bd06b-c4da-4bdc-b1cd-912f1e4ea625','2026-11-06 13:35:48',4,'REFRESH',1,'2026-11-05 13:35:48'),(66,'f1bac0a5-fc09-4062-8ad9-a1e7df3d027a','2026-11-06 15:03:08',4,'REFRESH',1,'2026-11-05 15:03:08'),(67,'301def0f-abdc-48ea-a3b0-44a05199fb51','2026-11-06 15:43:27',4,'REFRESH',1,'2026-11-05 15:43:27'),(68,'3d0b318d-8e09-4723-891f-dd4130dea9dd','2026-11-06 20:45:34',4,'REFRESH',1,'2026-11-05 20:45:34'),(69,'f71eeaf2-8c4f-4fd8-b8bb-571eaac9d9f6','2026-11-06 20:49:37',4,'REFRESH',1,'2026-11-05 20:49:37'),(70,'a523681e-14e1-4272-ad0c-c507ea9fb0a3','2026-11-06 20:51:30',203,'REFRESH',1,'2026-11-05 20:51:30'),(71,'1f180503-2af2-46c8-b6f1-34cb283df300','2026-11-06 21:04:41',6,'REFRESH',1,'2026-11-05 21:04:41'),(72,'59e35155-712b-486e-81a0-e7e6d9c66c70','2026-11-06 21:05:36',4,'REFRESH',1,'2026-11-05 21:05:36'),(73,'5e828179-7407-406a-be93-e28d3c6091e2','2026-11-06 21:50:42',4,'REFRESH',1,'2026-11-05 21:50:42'),(74,'bf887eea-8e42-4c47-bd87-2036e1b6089e','2026-11-07 09:55:08',4,'REFRESH',1,'2026-11-06 09:55:08'),(75,'31ed3b75-fbd9-4095-b887-7bb6cebb3fdf','2026-11-07 12:03:38',4,'REFRESH',1,'2026-11-06 12:03:38'),(76,'818803f4-4e67-42c7-a1d2-c2c521581b16','2026-11-07 12:06:38',7,'REFRESH',1,'2026-11-06 12:06:38'),(77,'302930f1-ccfa-4721-860f-e3c86da7b817','2026-11-07 12:06:48',203,'REFRESH',1,'2026-11-06 12:06:48'),(78,'007bb6f5-b7ea-44ae-bc14-eb57cba14f29','2026-11-07 12:09:04',203,'REFRESH',1,'2026-11-06 12:09:04'),(79,'5875bfb0-2091-414b-b6db-cb95173409b7','2026-11-07 12:10:03',7,'REFRESH',1,'2026-11-06 12:10:03'),(80,'961e8dca-59f8-4157-b210-6b3933afcca2','2026-11-07 12:11:40',4,'REFRESH',1,'2026-11-06 12:11:40'),(81,'f48d8ce9-a06b-43d2-ae72-744c8f3b753a','2026-11-07 12:13:06',7,'REFRESH',1,'2026-11-06 12:13:06'),(82,'2be91f48-07bf-40a0-a846-786f433b2259','2026-11-07 12:13:16',4,'REFRESH',1,'2026-11-06 12:13:16'),(83,'f832a13e-ac1f-47c0-9ac4-54ec0252f0e2','2026-11-07 13:33:45',4,'REFRESH',1,'2026-11-06 13:33:45'),(84,'5ddda1e7-1e6b-4b86-a83d-c4c293e11db2','2026-11-07 14:33:28',4,'REFRESH',1,'2026-11-06 14:33:28'),(85,'0af9c676-554a-4a62-a01a-098e98094ebb','2026-11-07 15:12:00',4,'REFRESH',1,'2026-11-06 15:12:00'),(86,'2f6b5f1e-b72a-49b3-82ac-0945f62200d0','2026-11-07 16:04:32',4,'REFRESH',1,'2026-11-06 16:04:32'),(87,'97143f86-e392-4be9-8d5f-23c0490a7ed7','2026-11-07 17:10:02',4,'REFRESH',1,'2026-11-06 17:10:02'),(88,'51e87c15-53bf-41ad-8e7c-e46ad47523c5','2026-11-07 17:10:08',7,'REFRESH',1,'2026-11-06 17:10:08'),(89,'7ae1b43a-c089-49cb-ab06-41896d964cec','2026-11-07 17:10:33',6,'REFRESH',1,'2026-11-06 17:10:33'),(90,'fd4a03e4-badc-412d-85c7-c3dbde5eafa3','2026-11-07 17:14:40',4,'REFRESH',1,'2026-11-06 17:14:40'),(91,'6f828709-34f0-4fd6-bef5-6ad747c83520','2026-11-07 18:19:02',4,'REFRESH',1,'2026-11-06 18:19:02'),(92,'7108544e-1f95-406f-a53e-31decaef99b6','2026-11-07 18:26:43',203,'REFRESH',1,'2026-11-06 18:26:43'),(93,'54c17cf1-f187-4fa5-a1db-937abcb3318b','2026-11-07 18:33:52',203,'REFRESH',1,'2026-11-06 18:33:52'),(94,'776fd8a4-11c9-4129-904a-484463dc2665','2026-11-07 18:38:49',7,'REFRESH',1,'2026-11-06 18:38:49'),(95,'d5fb99d0-6511-47bd-83a7-b45cb40112a9','2026-11-07 18:40:59',4,'REFRESH',1,'2026-11-06 18:40:59'),(96,'bdeb5936-8ac1-4e67-a299-10d53ad7a746','2026-11-07 19:13:57',7,'REFRESH',1,'2026-11-06 19:13:57'),(97,'d407e52c-324b-4c6d-ac5f-1aad4683a930','2026-11-07 19:51:06',4,'REFRESH',1,'2026-11-06 19:51:06'),(98,'7deed1be-7b4f-4903-95d1-ac9600c29c8b','2026-11-07 19:55:21',7,'REFRESH',1,'2026-11-06 19:55:21'),(99,'4744a34b-f73b-40bf-ada6-7fe6ad2f8c9d','2026-11-07 20:09:49',203,'REFRESH',1,'2026-11-06 20:09:49'),(100,'1d593f22-28a8-4279-bf62-ad35745fb6e0','2026-11-07 20:13:07',203,'REFRESH',1,'2026-11-06 20:13:07'),(101,'8b723600-8ade-4593-a403-7a85fc1b84f5','2026-11-07 20:13:07',203,'REFRESH',1,'2026-11-06 20:13:07'),(102,'82292ba0-32f4-4691-9bd2-32afe4aaefcb','2026-11-07 20:13:07',203,'REFRESH',1,'2026-11-06 20:13:07'),(103,'30ac71da-4add-4c1e-94ad-849a3d0839e0','2026-11-07 20:13:25',5,'REFRESH',1,'2026-11-06 20:13:25'),(104,'f5e7a70d-c084-4061-87b1-888856ffe5e7','2026-11-07 20:14:57',8,'REFRESH',1,'2026-11-06 20:14:57'),(105,'bad457df-61ac-42fd-913a-593cdd1aa2fc','2026-11-07 20:15:39',4,'REFRESH',1,'2026-11-06 20:15:39'),(106,'f2d32954-e6d3-4d1d-92da-f217b83f9809','2026-11-07 20:23:59',203,'REFRESH',1,'2026-11-06 20:23:59'),(107,'896d37c5-821b-4a89-bc51-34f6a0316052','2026-11-07 20:31:51',4,'REFRESH',1,'2026-11-06 20:31:51'),(108,'93a4e49c-cd2f-4c19-add3-e37217c41aff','2026-11-07 20:47:03',203,'REFRESH',1,'2026-11-06 20:47:03'),(109,'a1716f40-8d27-451e-82d5-96db8232e8c5','2026-11-07 20:58:34',7,'REFRESH',1,'2026-11-06 20:58:34'),(110,'2444739f-9b88-4df5-a786-c508e715b87c','2026-11-09 07:33:06',4,'REFRESH',1,'2026-11-08 07:33:06'),(111,'1b763fe5-dc2b-41c4-a628-124b47371968','2026-11-09 07:39:26',4,'REFRESH',1,'2026-11-08 07:39:26'),(112,'1243ab58-e374-406a-b684-3c95c80d4031','2026-11-09 07:45:04',7,'REFRESH',1,'2026-11-08 07:45:04'),(113,'38faeee4-d3d5-4bc5-85e6-5350161af722','2026-11-09 07:45:17',8,'REFRESH',1,'2026-11-08 07:45:17'),(114,'f0dcfb3e-926a-4da0-bfe1-caa96534eddf','2026-11-09 08:12:54',4,'REFRESH',1,'2026-11-08 08:12:54'),(115,'675f8d6d-ca05-46ec-ad54-17bee24f15cb','2026-11-09 08:14:57',4,'REFRESH',1,'2026-11-08 08:14:57'),(116,'7a93d1e1-7ee1-4ae2-92e1-a18114162a98','2026-11-09 08:22:00',4,'REFRESH',1,'2026-11-08 08:22:00'),(117,'84fecc2b-d3a8-4d5c-a221-3e08612a442c','2026-11-09 08:55:00',4,'REFRESH',1,'2026-11-08 08:55:00'),(118,'5ac41814-3b2b-4ae2-91cc-eb0bee3f67c4','2026-11-09 11:53:29',4,'REFRESH',1,'2026-11-08 11:53:29'),(119,'0f43ab32-a1e2-4d87-b544-06da8ca38754','2026-11-09 11:56:47',4,'REFRESH',1,'2026-11-08 11:56:47'),(120,'b6f35027-4de0-4772-8825-0231cc9963c8','2026-11-09 12:05:36',4,'REFRESH',1,'2026-11-08 12:05:36'),(121,'c0516f5e-7697-4d45-9b1f-58e1124af011','2026-11-09 12:12:09',4,'REFRESH',1,'2026-11-08 12:12:09'),(122,'bf4fc906-55ca-49b9-aa22-b86805f8c102','2026-11-09 12:21:44',4,'REFRESH',1,'2026-11-08 12:21:44'),(123,'7397d028-7d25-4c9d-a3e4-430575144185','2026-11-09 12:26:03',4,'REFRESH',1,'2026-11-08 12:26:03'),(124,'258f1aad-10c7-4c49-8abd-9bbd9f5e4c51','2026-11-09 12:28:22',4,'REFRESH',1,'2026-11-08 12:28:22'),(125,'dc24d6c2-2709-4549-8eb4-282597098ed5','2026-11-09 12:29:26',4,'REFRESH',1,'2026-11-08 12:29:26'),(126,'8a2b9d9d-49db-4a42-84eb-750592148650','2026-11-09 13:22:03',4,'REFRESH',1,'2026-11-08 13:22:03'),(127,'8f6cf58d-10dc-4067-b1ab-99fbecfaacc5','2026-11-09 13:38:52',4,'REFRESH',1,'2026-11-08 13:38:52'),(128,'4589f881-3e2d-4d17-9213-38802c942c43','2026-11-09 13:39:11',4,'REFRESH',1,'2026-11-08 13:39:11'),(129,'b7dc930f-2637-4c29-90bb-c3059b942e3f','2026-11-09 14:17:45',4,'REFRESH',1,'2026-11-08 14:17:45'),(130,'dbe5e4c1-a857-4946-9a12-7ee42c37e680','2026-11-09 14:25:22',203,'REFRESH',1,'2026-11-08 14:25:22'),(131,'8de7afaf-b60f-419c-bf2c-47003504021b','2026-11-09 14:33:17',4,'REFRESH',1,'2026-11-08 14:33:17'),(132,'8c0a12de-8178-4b0f-804a-d9bd5dcd78c6','2026-11-09 14:35:52',7,'REFRESH',1,'2026-11-08 14:35:52'),(133,'c8f13568-9a29-4571-a322-4a58f5db2a7b','2026-11-09 14:57:07',4,'REFRESH',1,'2026-11-08 14:57:07'),(134,'febd30bd-bc7a-432a-8cc3-9f6d93589003','2026-11-09 15:02:28',7,'REFRESH',1,'2026-11-08 15:02:28'),(135,'28a3ccfd-7f18-495f-9c96-3c4af4ac8e2d','2026-11-09 15:06:03',4,'REFRESH',1,'2026-11-08 15:06:03'),(136,'3e74aec4-e50b-42ef-bc4d-109128f429a7','2026-11-09 15:23:50',4,'REFRESH',1,'2026-11-08 15:23:50'),(137,'b8a06f7a-23b5-4414-8d9e-d06ed8c6bf3e','2026-11-09 15:45:16',7,'REFRESH',1,'2026-11-08 15:45:16'),(138,'c6dce1f9-0333-42b9-aa28-244e30c59dea','2026-11-09 16:18:58',8,'REFRESH',1,'2026-11-08 16:18:58'),(139,'dd744d10-2302-48e1-9efb-1d12572ccb24','2026-11-09 16:27:36',4,'REFRESH',1,'2026-11-08 16:27:36'),(140,'b71fc80f-090f-4a68-9c33-bd297831c0c4','2026-11-09 16:29:58',7,'REFRESH',1,'2026-11-08 16:29:58'),(141,'de164699-7fc9-4322-853f-c3fe5bfdf0ed','2026-11-09 16:37:07',4,'REFRESH',1,'2026-11-08 16:37:07'),(142,'81eda69f-5fd6-4e43-87f2-0a67b7e2a097','2026-11-09 16:48:45',4,'REFRESH',1,'2026-11-08 16:48:45'),(143,'b3ec2de1-de1a-49b9-9240-94653e7edb03','2026-11-09 16:49:53',4,'REFRESH',1,'2026-11-08 16:49:53'),(144,'cbe1aa33-9008-4fb0-bcbb-c09e1fd9acda','2026-11-09 16:54:13',7,'REFRESH',1,'2026-11-08 16:54:13'),(145,'4410ad39-743a-4251-b19b-9e4db8271c52','2026-11-09 16:57:18',4,'REFRESH',1,'2026-11-08 16:57:18'),(146,'38c845af-aaa1-4ab5-baf1-a48b840567e5','2026-11-09 16:57:24',7,'REFRESH',1,'2026-11-08 16:57:24'),(147,'f55d820e-01ea-48ee-91e0-4a3a1e38c1aa','2026-11-09 17:17:11',4,'REFRESH',1,'2026-11-08 17:17:11'),(148,'7e2dbdc6-f0dc-4ffa-bf3e-5ecb6f046329','2026-11-09 17:56:04',4,'REFRESH',1,'2026-11-08 17:56:04'),(149,'58cdf67e-8be7-417b-8f82-ed12e055f847','2026-11-09 18:07:12',8,'REFRESH',1,'2026-11-08 18:07:12'),(150,'7c1944cb-507c-45dc-a662-771621040577','2026-11-09 18:26:55',4,'REFRESH',1,'2026-11-08 18:26:55'),(151,'8c26fac5-fae7-474f-83cb-529d89086c18','2026-11-09 18:48:33',4,'REFRESH',1,'2026-11-08 18:48:33'),(152,'8b37359d-ec3e-4ab0-b12b-1386034e8d9f','2026-11-09 18:49:27',4,'REFRESH',1,'2026-11-08 18:49:27'),(153,'78199f17-9599-496c-894f-56dc0e6bdff1','2026-11-09 18:59:30',4,'REFRESH',1,'2026-11-08 18:59:30'),(154,'d9a35cc6-b432-4bc3-bcc1-45ab703ef4e7','2026-11-09 19:06:17',4,'REFRESH',1,'2026-11-08 19:06:17'),(155,'483ab56a-6b5f-4539-90f7-b7dcdb28611a','2026-11-09 19:10:33',4,'REFRESH',1,'2026-11-08 19:10:33'),(156,'9aa3cd2f-94cf-4d4e-a34a-660ae9991fb0','2026-11-09 19:17:05',4,'REFRESH',1,'2026-11-08 19:17:05'),(157,'4bab78f2-954a-4069-8655-5aed0e179417','2026-11-09 19:27:23',4,'REFRESH',1,'2026-11-08 19:27:23'),(158,'667858fe-a660-4a8a-8c01-e124317dd3a7','2026-11-09 20:30:34',4,'REFRESH',1,'2026-11-08 20:30:34'),(159,'b9671e70-f4a4-4440-8716-830c92e7069c','2026-11-09 20:33:20',8,'REFRESH',1,'2026-11-08 20:33:20'),(160,'3c4a3ced-cb18-46f9-a7c5-a4e0c13771f5','2026-11-09 20:39:27',7,'REFRESH',1,'2026-11-08 20:39:27'),(161,'4220d119-7682-430d-93ec-918a3a088950','2026-11-09 20:59:33',5,'REFRESH',1,'2026-11-08 20:59:33'),(162,'081e8253-e66e-4d71-a419-01a4af18f660','2026-11-09 21:17:13',6,'REFRESH',1,'2026-11-08 21:17:13'),(163,'dd9b3bea-4600-4a14-b0f9-1d861fda2e30','2026-11-09 21:24:36',161,'REFRESH',1,'2026-11-08 21:24:36'),(164,'7d1e018d-b5ba-4f87-bb7f-c86ba057f778','2026-11-09 21:59:36',4,'REFRESH',1,'2026-11-08 21:59:36'),(165,'5712f710-472f-4f57-9a92-7e9483f6813e','2026-11-09 22:05:49',6,'REFRESH',1,'2026-11-08 22:05:49'),(166,'805d374a-614d-438a-bf42-68726088b88d','2026-11-09 22:06:38',161,'REFRESH',1,'2026-11-08 22:06:38'),(167,'52be63b2-c18f-4cbc-8420-83806dec9989','2026-11-09 22:08:33',7,'REFRESH',1,'2026-11-08 22:08:33'),(168,'a7b7ee8d-79d5-440f-91d6-9dac517327ab','2026-11-09 22:09:48',5,'REFRESH',1,'2026-11-08 22:09:48'),(169,'ee74b1ca-fa52-4fc5-875c-1f8cb6cdc43a','2026-11-09 22:10:40',4,'REFRESH',1,'2026-11-08 22:10:40'),(170,'6cfdf058-5482-4dc4-94b7-790ef3a5b06a','2026-11-09 22:17:58',6,'REFRESH',1,'2026-11-08 22:17:58'),(171,'0bd98ac7-7b97-4275-a95a-1a0990ac6209','2026-11-09 22:29:36',161,'REFRESH',1,'2026-11-08 22:29:36'),(172,'2a700601-05db-4729-b5c3-fe2db60f981a','2026-11-09 22:33:40',4,'REFRESH',1,'2026-11-08 22:33:40'),(173,'8f5c528f-2d4e-4fa9-948f-b1ec0e7c2f23','2026-11-09 22:40:20',161,'REFRESH',1,'2026-11-08 22:40:20'),(174,'efd7a810-a9f7-4f4b-98e0-f3095da577a3','2026-11-09 22:47:29',4,'REFRESH',1,'2026-11-08 22:47:29'),(175,'b0f5cae8-ac00-41b0-bc94-1281330a3ccf','2026-11-09 23:23:25',4,'REFRESH',1,'2026-11-08 23:23:25'),(176,'198527ee-0219-43f4-a3df-b3ec9a7b2f0e','2026-11-10 00:38:19',4,'REFRESH',1,'2026-11-09 00:38:19'),(177,'f6f47f6a-75a3-4592-a53f-25969e7dd305','2026-11-10 00:57:53',4,'REFRESH',1,'2026-11-09 00:57:53'),(178,'bbb7a022-3cb5-4c77-98bf-aa6bb6e30dfa','2026-11-10 00:58:52',4,'REFRESH',1,'2026-11-09 00:58:52'),(179,'b7b577c0-d230-4d0d-94f8-e0a3ee817eb8','2026-11-10 01:16:36',7,'REFRESH',1,'2026-11-09 01:16:36'),(180,'a9ef0e87-aa1f-4247-bf05-140f973cd455','2026-11-10 01:17:31',4,'REFRESH',1,'2026-11-09 01:17:31'),(181,'9d80237c-b54b-4094-837d-c46217fdd523','2026-11-10 01:37:00',4,'REFRESH',1,'2026-11-09 01:37:00'),(182,'e93cea8c-930e-40f9-9992-6d3284c5e986','2026-11-10 13:14:16',4,'REFRESH',1,'2026-11-09 13:14:16'),(183,'9ccef4f1-5036-43ce-9145-c76ec3374679','2026-11-10 13:28:53',4,'REFRESH',1,'2026-11-09 13:28:53'),(184,'02913a93-4c2b-40a3-857e-4c6d40fed040','2026-11-10 13:55:27',4,'REFRESH',1,'2026-11-09 13:55:27'),(185,'cca0fb68-aacb-42d7-a5f9-cc42a1e170da','2026-11-10 14:29:32',4,'REFRESH',1,'2026-11-09 14:29:32'),(186,'368d067e-0962-4546-ad3a-25aa2ccc3d9f','2026-11-10 14:42:57',5,'REFRESH',1,'2026-11-09 14:42:57'),(187,'83c7da03-f3d6-44d4-9b2a-7131fa51dee2','2026-11-10 14:45:13',4,'REFRESH',1,'2026-11-09 14:45:13'),(188,'668f04e3-df07-42a2-a512-84f1e76061ea','2026-11-10 14:45:19',161,'REFRESH',1,'2026-11-09 14:45:19'),(189,'09c11944-382c-4762-b9dd-f50fea95114e','2026-11-10 14:46:06',7,'REFRESH',1,'2026-11-09 14:46:06'),(190,'ddc19a8a-88c4-4287-b79e-a0f95074f608','2026-11-10 14:46:55',4,'REFRESH',1,'2026-11-09 14:46:55'),(191,'1cb84d0e-99f3-4df7-bb6b-55ddec8c16ae','2026-11-10 14:50:31',4,'REFRESH',1,'2026-11-09 14:50:31'),(192,'9843d2b1-477a-425c-8ed8-4a90fad247b7','2026-11-10 14:53:41',4,'REFRESH',1,'2026-11-09 14:53:41'),(193,'67161bbc-b16c-4128-ba00-5f49c1022b30','2026-11-10 14:55:23',4,'REFRESH',1,'2026-11-09 14:55:23'),(194,'b2690013-a11e-448a-83eb-a4a640c5ac29','2026-11-10 15:05:14',4,'REFRESH',1,'2026-11-09 15:05:14'),(195,'7089c48f-45a3-46f1-9997-8c3b33d790fd','2026-11-10 15:15:28',4,'REFRESH',1,'2026-11-09 15:15:28'),(196,'beb68a2e-d3b5-4bc6-8576-14c8b5e31836','2026-11-10 15:48:47',4,'REFRESH',1,'2026-11-09 15:48:47'),(197,'ef9b34fa-1b96-4130-9f4c-d30e929531c2','2026-11-10 16:16:38',4,'REFRESH',1,'2026-11-09 16:16:38'),(198,'edb7fe73-a819-422d-97ef-eb142e8c0da2','2026-11-10 16:24:09',4,'REFRESH',1,'2026-11-09 16:24:09'),(199,'65cc32ab-8bce-4f40-89af-0870f142e958','2026-11-10 16:25:19',5,'REFRESH',1,'2026-11-09 16:25:19'),(200,'d652040e-8c56-4a34-89af-152967891777','2026-11-10 16:25:35',7,'REFRESH',1,'2026-11-09 16:25:35'),(201,'5efd4255-a5da-4d03-8aa9-0281f42acd01','2026-11-10 16:41:04',4,'REFRESH',1,'2026-11-09 16:41:04'),(202,'1c3cdecf-544a-492b-b462-0c57b9a57baa','2026-11-10 17:10:18',4,'REFRESH',1,'2026-11-09 17:10:18'),(203,'c240c4a6-1b8c-4786-9dcc-d7a3765948ef','2026-11-10 19:18:37',4,'REFRESH',1,'2026-11-09 19:18:37'),(204,'f29401c0-ab37-48be-9e92-b4f05d5c8543','2026-11-10 21:43:51',4,'REFRESH',1,'2026-11-09 21:43:51'),(205,'9a914c1a-8953-4725-8191-093eff8c6057','2026-11-10 22:19:51',7,'REFRESH',1,'2026-11-09 22:19:51'),(206,'e49fb9a7-085d-4e01-965d-27bdc259fb34','2026-11-10 22:26:36',6,'REFRESH',1,'2026-11-09 22:26:36'),(207,'3107a3c5-05f6-4ba8-8d5b-0ddc5bc859be','2026-11-10 22:53:28',6,'REFRESH',1,'2026-11-09 22:53:28'),(208,'400a1ee6-eca1-4616-9e2f-62637510cfa6','2026-11-10 23:00:27',4,'REFRESH',1,'2026-11-09 23:00:27'),(209,'e05e03a4-a6fe-4777-8dfc-2e304762f26c','2026-11-10 23:10:15',4,'REFRESH',1,'2026-11-09 23:10:15'),(210,'afdb1e51-1af9-43e9-bb99-689f84a70986','2026-11-10 23:12:05',4,'REFRESH',1,'2026-11-09 23:12:05'),(211,'2f07f178-0970-46cd-aed1-905e4c1e9d07','2026-11-10 23:12:32',6,'REFRESH',1,'2026-11-09 23:12:32'),(212,'2570863f-4826-449d-9677-5896780c6dd4','2026-11-10 23:33:33',6,'REFRESH',1,'2026-11-09 23:33:33'),(213,'c7d2f409-8e80-47d2-90d9-216ff74423c3','2026-11-10 23:44:02',7,'REFRESH',1,'2026-11-09 23:44:02'),(214,'d289da1d-25db-4939-8853-91cde4a77ae3','2026-11-11 00:13:43',7,'REFRESH',1,'2026-11-10 00:13:43'),(215,'1a7a52dc-6622-458c-8830-fcb021f36b67','2026-11-11 00:13:52',4,'REFRESH',1,'2026-11-10 00:13:52'),(216,'0da73bb3-d07a-4d2c-8e27-8fa604bbd3e8','2026-11-12 13:58:09',4,'REFRESH',1,'2026-11-11 13:58:09'),(217,'d19fc567-e124-425a-881c-d656643082ae','2026-11-12 13:59:23',7,'REFRESH',1,'2026-11-11 13:59:23'),(218,'73d4733a-99f6-4c93-82b8-892d0f288f41','2026-11-12 14:02:57',4,'REFRESH',1,'2026-11-11 14:02:57'),(219,'9afd1f50-e0ac-42d7-b16a-ce2edca80edd','2026-11-12 14:03:08',7,'REFRESH',1,'2026-11-11 14:03:08'),(220,'1087df86-1ae3-4d51-8061-6a1e392622fc','2026-11-12 14:07:15',161,'REFRESH',1,'2026-11-11 14:07:15'),(221,'6793125d-26c4-43a1-b142-d8823b88cc61','2026-11-12 14:14:07',161,'REFRESH',1,'2026-11-11 14:14:07'),(222,'8c924585-4a00-4f80-a9c7-c7556d0badbd','2026-11-12 14:14:26',4,'REFRESH',1,'2026-11-11 14:14:26'),(223,'bde2ae37-abc9-4910-8a5a-fd0ca3795bd5','2026-11-12 14:14:43',4,'REFRESH',1,'2026-11-11 14:14:43'),(224,'d1fbec6a-49d2-4bfe-892f-81dfee066c50','2026-11-12 14:14:47',161,'REFRESH',1,'2026-11-11 14:14:47'),(225,'4f04391a-a1c1-49b6-9090-35d6a92888bc','2026-11-12 14:27:35',161,'REFRESH',1,'2026-11-11 14:27:35'),(226,'f2c1ff36-01ed-49bf-a2dc-60f7416078a6','2026-11-12 14:27:47',7,'REFRESH',1,'2026-11-11 14:27:47'),(227,'1d29c46b-7f4e-4e15-bd77-7d15e64bc7a0','2026-11-12 14:28:35',4,'REFRESH',1,'2026-11-11 14:28:35'),(228,'566e94da-8b14-4c8d-b796-cabc7ce2904b','2026-11-12 14:32:09',7,'REFRESH',1,'2026-11-11 14:32:09'),(229,'1008ea5d-e4f0-4d21-8fee-654f6c058c93','2026-11-12 15:05:56',4,'REFRESH',1,'2026-11-11 15:05:56'),(230,'2b8e0a1e-5860-4512-ad45-2f8187cdb68d','2026-11-12 15:46:22',4,'REFRESH',1,'2026-11-11 15:46:22'),(231,'adf83253-60b0-4835-a0e5-72952812130f','2026-11-12 15:46:35',161,'REFRESH',1,'2026-11-11 15:46:35'),(232,'6482c1f9-47da-454f-a304-ad7137d9be35','2026-11-12 15:47:40',7,'REFRESH',1,'2026-11-11 15:47:40'),(233,'a6530aad-e3e6-42f0-8eed-12ddfdab4c95','2026-11-12 15:47:56',4,'REFRESH',1,'2026-11-11 15:47:56'),(234,'ff599257-e5c2-4d6c-a98c-4dcf683f6529','2026-11-12 16:05:30',4,'REFRESH',1,'2026-11-11 16:05:30'),(235,'fa283e8f-a28a-44d2-89d7-32b337748541','2026-11-12 16:12:01',4,'REFRESH',1,'2026-11-11 16:12:01'),(236,'8a250ff7-a5ea-4a96-9156-3785b32b208b','2026-11-12 16:19:39',4,'REFRESH',1,'2026-11-11 16:19:39'),(237,'165ad2be-cc13-4509-8365-8d1e38fc60e9','2026-11-12 16:19:54',7,'REFRESH',1,'2026-11-11 16:19:54'),(238,'400bc7b3-fa85-41b2-a25f-f0fd131afd45','2026-11-12 16:20:24',4,'REFRESH',1,'2026-11-11 16:20:24'),(239,'db3ba77f-0cf7-4bb2-beeb-6384ea2ce34d','2026-11-12 16:21:25',8,'REFRESH',0,'2026-11-11 16:21:25'),(240,'eb1ab3b9-513d-490d-afe6-965e392b8fd7','2026-11-12 16:50:49',4,'REFRESH',1,'2026-11-11 16:50:49'),(241,'093eb5e3-9535-45d0-a896-62a8fa20db9d','2026-11-12 18:04:38',4,'REFRESH',1,'2026-11-11 18:04:38'),(242,'5caa1055-0016-4a63-bc0c-1992bfd605e9','2026-11-13 19:36:05',4,'REFRESH',1,'2026-11-12 19:36:05'),(243,'c68d6e97-f9d0-4f46-a8b1-3f8653d30c83','2026-11-13 19:39:44',4,'REFRESH',1,'2026-11-12 19:39:44'),(244,'9b38a9eb-3739-40c2-b324-a52fcfc1a043','2026-11-13 19:47:53',4,'REFRESH',1,'2026-11-12 19:47:53'),(245,'695c8dd6-3b2c-456e-a7d0-1acfc23baac7','2026-11-13 19:50:06',4,'REFRESH',1,'2026-11-12 19:50:06'),(246,'3a2218f1-0118-4e9a-baff-2b2cb3f07cf8','2026-11-13 19:55:14',4,'REFRESH',1,'2026-11-12 19:55:14'),(247,'a4fb90c5-735f-41ce-8324-0f4adecf9ade','2026-11-13 19:59:14',4,'REFRESH',1,'2026-11-12 19:59:14'),(248,'3390b76c-6914-4dc9-a158-09e24179f9e9','2026-11-13 20:40:54',4,'REFRESH',1,'2026-11-12 20:40:54'),(249,'b671a70d-622a-4db6-823a-ac2f27f0e40a','2026-11-13 21:32:47',4,'REFRESH',1,'2026-11-12 21:32:47'),(250,'a5962ad1-e13f-4081-9f4b-dd0b3275302d','2026-11-13 21:44:43',4,'REFRESH',1,'2026-11-12 21:44:43'),(251,'d5099e87-401d-434b-afcf-e46f6ebcab13','2026-11-13 22:13:37',4,'REFRESH',1,'2026-11-12 22:13:37'),(252,'30f838dc-849c-4a08-9905-3f29c7441f3f','2026-11-13 22:41:55',4,'REFRESH',1,'2026-11-12 22:41:55'),(253,'862a0fe7-75f5-4567-b440-1e732e2fbd31','2026-11-14 00:31:49',4,'REFRESH',1,'2026-11-13 00:31:49'),(254,'974c6ef5-af0e-4c43-821e-597eec42ca0e','2026-11-14 00:36:21',4,'REFRESH',1,'2026-11-13 00:36:21'),(255,'07556db3-4f5f-46f3-b60c-ce108b500d93','2026-11-14 13:53:42',4,'REFRESH',1,'2026-11-13 13:53:42'),(256,'093ef524-a769-4100-abc8-acde07c6130d','2026-11-14 19:52:09',4,'REFRESH',1,'2026-11-13 19:52:09'),(257,'14beb8a9-7a00-49b2-9488-6a89a3b4913f','2026-11-14 19:53:15',7,'REFRESH',1,'2026-11-13 19:53:15'),(258,'5041734e-0e95-41b6-a7f4-0329c0cae136','2026-11-14 19:54:59',4,'REFRESH',1,'2026-11-13 19:54:59'),(259,'4e5692a1-a9e1-4d89-80c0-95376aaed658','2026-11-14 19:55:46',7,'REFRESH',1,'2026-11-13 19:55:46'),(260,'3a0075e1-2ea6-49c3-bbf5-962bdb420627','2026-11-14 19:57:42',7,'REFRESH',1,'2026-11-13 19:57:42'),(261,'31ba85e2-a74b-48a8-bdfb-3e1a490cd51c','2026-11-14 19:58:23',4,'REFRESH',1,'2026-11-13 19:58:23'),(262,'d891d473-bcc6-4d13-bb87-5876fa01e641','2026-11-14 20:30:10',4,'REFRESH',1,'2026-11-13 20:30:10'),(263,'1839be98-0f64-4369-a50b-1d547bd9f32c','2026-11-14 20:30:50',7,'REFRESH',1,'2026-11-13 20:30:50'),(264,'12cbd40e-07bd-444c-b2d2-3c09797cd2a4','2026-11-14 20:48:32',161,'REFRESH',1,'2026-11-13 20:48:32'),(265,'cf56211d-13d4-48b0-91cf-bb24ff18d66e','2026-11-14 20:55:39',4,'REFRESH',1,'2026-11-13 20:55:39'),(266,'e654cf62-da4b-4fb1-873e-3fd1f2c68c8c','2026-11-14 21:09:33',4,'REFRESH',1,'2026-11-13 21:09:33'),(267,'1609eeab-47df-4b9e-8392-bad65462174e','2026-11-14 21:10:48',7,'REFRESH',1,'2026-11-13 21:10:48'),(268,'95e88797-fefd-4e32-87c4-c5db8dd5cfe0','2026-11-15 11:30:26',4,'REFRESH',1,'2026-11-14 11:30:26'),(269,'1b609f9d-cb17-4658-9ee9-8ed753b01a1d','2026-11-15 11:32:37',268,'REFRESH',0,'2026-11-14 11:32:37'),(270,'ddc27b9d-5ffa-4fc4-9e6b-60939392c8cc','2026-11-15 11:49:00',4,'REFRESH',1,'2026-11-14 11:49:00'),(271,'cc999fc6-9c80-4bd9-9769-6bd15d34a7be','2026-11-15 11:50:29',7,'REFRESH',1,'2026-11-14 11:50:29'),(272,'d014969c-6e82-4e2c-b721-cc09fe17b19f','2026-11-15 12:02:33',4,'REFRESH',1,'2026-11-14 12:02:33'),(273,'e0e7a698-bf69-438d-ab60-7c48c6c7c352','2026-11-15 12:02:36',7,'REFRESH',1,'2026-11-14 12:02:36'),(274,'94161672-a3c8-444e-bc27-2be02f95ceef','2026-11-15 12:07:36',4,'REFRESH',1,'2026-11-14 12:07:36'),(275,'09fbb333-9dfd-47bb-8b1c-da36e8e5f903','2026-11-15 12:07:42',7,'REFRESH',1,'2026-11-14 12:07:42'),(276,'ba02be80-e7c9-4914-b82a-25829a00b187','2026-11-15 12:25:53',4,'REFRESH',1,'2026-11-14 12:25:53'),(277,'cb671600-036e-45b1-9e7f-bd7d8cf2afbc','2026-11-15 12:26:18',7,'REFRESH',1,'2026-11-14 12:26:18'),(278,'c6bc4834-a9f3-48c0-81ca-02fafc9dcd36','2026-11-15 12:27:46',4,'REFRESH',1,'2026-11-14 12:27:46'),(279,'817e69e7-9b34-4836-8acc-d601546dd481','2026-11-15 12:27:50',7,'REFRESH',1,'2026-11-14 12:27:50'),(280,'4a48e7ab-be3b-4be3-aaec-63a265a2561a','2026-11-15 12:30:21',7,'REFRESH',1,'2026-11-14 12:30:21'),(281,'04456fd1-8931-45e8-8582-8f76f06a2d6a','2026-11-15 12:32:44',4,'REFRESH',1,'2026-11-14 12:32:44'),(282,'8593a06b-b315-4010-b641-90295ae90408','2026-11-15 12:42:28',7,'REFRESH',1,'2026-11-14 12:42:28'),(283,'38b3970a-1f4b-4c77-8016-eb59f5fab1e1','2026-11-15 12:42:41',4,'REFRESH',1,'2026-11-14 12:42:41'),(284,'ffe5ad7c-2932-4c03-bfef-3ff69d998d8d','2026-11-15 13:07:33',4,'REFRESH',1,'2026-11-14 13:07:33'),(285,'3fef543f-52b9-42d5-9e9e-82814f582e36','2026-11-15 16:04:56',4,'REFRESH',1,'2026-11-14 16:04:56'),(286,'f5ad9096-09d6-4179-87b8-b8c79f4b5188','2026-11-15 16:15:07',4,'REFRESH',1,'2026-11-14 16:15:07'),(287,'8c2ba875-b912-41b5-b921-0cae73c4259b','2026-11-15 16:25:25',7,'REFRESH',1,'2026-11-14 16:25:25'),(288,'f8294a4c-2177-4f6b-bb6d-6280c385106a','2026-11-15 16:36:28',4,'REFRESH',1,'2026-11-14 16:36:28'),(289,'ec25ae52-c9ff-4797-8f66-f7a1ddd33457','2026-11-15 16:37:23',7,'REFRESH',1,'2026-11-14 16:37:23'),(290,'cb9304a7-3fce-480c-b2e1-874a555d8ff7','2026-11-15 16:46:16',4,'REFRESH',1,'2026-11-14 16:46:16'),(291,'43837068-38b0-483a-84f7-0cfbd3462d99','2026-11-15 16:46:37',7,'REFRESH',1,'2026-11-14 16:46:37'),(292,'f10aa63c-f6da-4e5e-9f21-4348b6118a27','2026-11-15 17:09:16',4,'REFRESH',1,'2026-11-14 17:09:16'),(293,'8390bb4e-6ce2-4e1d-a64e-f0ee03a3b7e8','2026-11-15 17:10:53',7,'REFRESH',1,'2026-11-14 17:10:53'),(294,'4a2c1898-45a4-4ab5-b287-280d471458d2','2026-11-15 17:24:01',4,'REFRESH',1,'2026-11-14 17:24:01'),(295,'f409cb87-5e3a-40a6-99d2-af7ccf7f9d0d','2026-11-15 17:24:04',7,'REFRESH',1,'2026-11-14 17:24:04'),(296,'fd7a0e8d-726f-407c-82c6-2165119e6bd1','2026-11-15 17:29:20',7,'REFRESH',1,'2026-11-14 17:29:20'),(297,'52510283-226b-45e1-b5d9-4d6a93781d91','2026-11-15 17:30:31',4,'REFRESH',1,'2026-11-14 17:30:31'),(298,'36502afb-4fda-4b13-b48d-98ba87e9846d','2026-11-15 17:38:36',4,'REFRESH',1,'2026-11-14 17:38:36'),(299,'514038c4-a5f4-48f1-8fda-f06036eea100','2026-11-15 17:40:00',7,'REFRESH',1,'2026-11-14 17:40:00'),(300,'ea3fa668-46bb-4a67-bb71-d3864b6fbafe','2026-11-15 19:39:04',4,'REFRESH',1,'2026-11-14 19:39:04'),(301,'62d259b7-b3aa-45f9-bb86-a0562c0ee569','2026-11-15 19:41:12',7,'REFRESH',1,'2026-11-14 19:41:12'),(302,'51e95869-0d65-4d00-8773-7a6793bb223c','2026-11-15 19:54:16',4,'REFRESH',1,'2026-11-14 19:54:16'),(303,'83c17600-f24e-4868-9329-f4378186babc','2026-11-15 20:05:55',4,'REFRESH',1,'2026-11-14 20:05:55'),(304,'8a0aadb8-683c-436b-b1a1-af176a4eee9c','2026-11-15 20:52:35',4,'REFRESH',1,'2026-11-14 20:52:35'),(305,'3504b7ad-0488-46f7-8926-90ee99179484','2026-11-16 14:00:03',4,'REFRESH',1,'2026-11-15 14:00:03'),(306,'d51a48d9-58d7-4655-8848-da2aac83efd3','2026-11-16 14:12:14',4,'REFRESH',1,'2026-11-15 14:12:14'),(307,'553377ef-9a64-4031-b51c-e8fe1a7edfee','2026-11-16 14:12:37',7,'REFRESH',0,'2026-11-15 14:12:37'),(308,'65035cb4-14da-411a-aa08-f2c5e9a9672e','2026-11-16 16:15:39',4,'REFRESH',1,'2026-11-15 16:15:39'),(309,'b7987c6c-da6c-49d9-a819-2f79e84e9fa1','2026-11-17 20:26:02',4,'REFRESH',1,'2026-11-16 20:26:02'),(310,'e7980e17-35a0-42e5-b84e-4cedb381f831','2026-11-17 21:38:13',4,'REFRESH',1,'2026-11-16 21:38:13'),(311,'099dc1ba-0d0f-4c9d-adcb-4dd3bf230915','2026-11-19 08:55:16',4,'REFRESH',1,'2026-11-18 08:55:16'),(312,'0dc4abcc-e598-4ba9-b607-fa1e611cace9','2026-11-19 10:56:09',4,'REFRESH',1,'2026-11-18 10:56:09'),(313,'2034f53d-c2ac-4196-ac40-73c2d1cd43db','2026-11-19 15:10:34',4,'REFRESH',1,'2026-11-18 15:10:34'),(314,'abe1b089-8aa4-4366-8728-326ac29547b2','2026-11-19 21:09:36',4,'REFRESH',1,'2026-11-18 21:09:36'),(315,'14636c2d-d09b-4116-9284-7afc9dd06467','2026-11-19 21:14:35',4,'REFRESH',1,'2026-11-18 21:14:35'),(316,'aba53c35-4dfe-4d8a-bb2d-1691395fe77b','2026-11-20 09:46:26',4,'REFRESH',1,'2026-11-19 09:46:26'),(317,'b9df400b-54c4-430c-8f63-91ec7f87fabd','2026-11-20 12:54:30',4,'REFRESH',1,'2026-11-19 12:54:30'),(318,'70370e86-2c14-4b77-b86b-85bad93265b4','2026-11-20 12:59:11',4,'REFRESH',1,'2026-11-19 12:59:11'),(319,'f4e7523a-962a-4610-88d9-8f735306d8e1','2026-11-20 13:18:09',4,'REFRESH',1,'2026-11-19 13:18:10'),(320,'c83436d6-8ec6-4b89-bfb4-4c5338f7a006','2026-11-20 13:40:01',4,'REFRESH',1,'2026-11-19 13:40:01'),(321,'5c70ff93-b6d8-4dab-b669-7352c2ef96bb','2026-11-20 13:58:24',4,'REFRESH',1,'2026-11-19 13:58:24'),(322,'d178850d-2cf1-4bb2-b61b-4de2b1feae51','2026-11-20 14:09:04',4,'REFRESH',1,'2026-11-19 14:09:04'),(323,'a40ce1d5-c801-4885-b07f-d3c10ca82679','2026-11-21 09:09:12',4,'REFRESH',1,'2026-11-20 09:09:12'),(324,'6960220f-483b-4646-8de4-14f868d4a162','2026-11-21 10:14:14',269,'REFRESH',1,'2026-11-20 10:14:14'),(325,'84f3c006-423a-40ee-9f72-1e4b7a680a15','2026-11-21 10:14:41',4,'REFRESH',1,'2026-11-20 10:14:41'),(326,'0e19760b-4353-4f71-948a-88fdba8b920d','2026-11-21 10:15:10',4,'REFRESH',1,'2026-11-20 10:15:10'),(327,'fee62d2d-b7ae-4aa9-bbcd-ef29f7e35e30','2026-11-21 10:23:55',4,'REFRESH',1,'2026-11-20 10:23:55'),(328,'4ea55347-18c4-4393-aefd-2e1ecdbf4dc9','2026-11-21 11:01:56',4,'REFRESH',1,'2026-11-20 11:01:56'),(329,'0dcfe8eb-ae96-47f5-8d36-ddee53d9799d','2026-11-21 11:02:43',269,'REFRESH',1,'2026-11-20 11:02:43'),(330,'22c88c96-450b-432f-bae1-74cb505a0785','2026-11-21 11:03:04',4,'REFRESH',1,'2026-11-20 11:03:04'),(331,'59e4a8ed-8365-4d05-a027-5f914b7a3bc5','2026-11-21 11:04:07',269,'REFRESH',1,'2026-11-20 11:04:07'),(332,'3551292d-2a5e-476d-9a6b-8d28395b2f8d','2026-11-21 11:06:21',4,'REFRESH',1,'2026-11-20 11:06:21'),(333,'d0629311-6847-4cf8-9be0-5e70493d7bd5','2026-11-21 12:28:56',4,'REFRESH',1,'2026-11-20 12:28:56'),(334,'03cc59d3-31f7-4480-bef5-56b503da26e5','2026-11-21 12:35:36',269,'REFRESH',1,'2026-11-20 12:35:36'),(335,'c9b225fb-eb69-4ac0-ba12-29b3102e528e','2026-11-21 12:36:19',4,'REFRESH',1,'2026-11-20 12:36:19'),(336,'6351e0b4-ea8b-44ff-969c-1965450df5e2','2026-11-21 12:38:24',269,'REFRESH',1,'2026-11-20 12:38:24'),(337,'76453ac9-ebaf-42be-9c19-394d08d35513','2026-11-21 12:47:03',4,'REFRESH',1,'2026-11-20 12:47:03'),(338,'3ed7538b-1837-4947-89f2-bc136d8f7d6a','2026-11-21 12:57:01',4,'REFRESH',1,'2026-11-20 12:57:01'),(339,'9f80381c-cfef-44df-9d51-c6491f1c09ff','2026-11-21 13:28:16',4,'REFRESH',1,'2026-11-20 13:28:16'),(340,'d1c3ae2d-8ad5-4604-a8ef-9712150f533f','2026-11-21 13:40:42',4,'REFRESH',1,'2026-11-20 13:40:42'),(341,'0e0c8c7f-ccd5-45f7-a2cd-49bd2e248299','2026-11-21 13:43:22',5,'REFRESH',1,'2026-11-20 13:43:22'),(342,'47abc2fd-c041-4e7b-9a79-feee234bee64','2026-11-21 13:58:44',4,'REFRESH',1,'2026-11-20 13:58:44'),(343,'7c2e7a79-78d0-4f5d-b4a0-9c651f0b63ad','2026-11-21 14:04:09',269,'REFRESH',1,'2026-11-20 14:04:09'),(344,'90d62fd2-2a0f-4153-a16e-31755a270540','2026-11-21 14:04:23',4,'REFRESH',1,'2026-11-20 14:04:23'),(345,'ed090147-c7a1-451a-8db0-598475bde9dc','2026-11-21 23:31:54',4,'REFRESH',1,'2026-11-20 23:31:54'),(346,'9a41d703-693e-4663-ab5a-f8bfb48f9dbb','2026-11-22 15:13:18',4,'REFRESH',1,'2026-11-21 15:13:18'),(347,'6d57986b-179d-4403-8834-38fba3618f15','2026-11-22 15:15:48',269,'REFRESH',1,'2026-11-21 15:15:48'),(348,'1bd67985-b892-4342-9f5f-d39c546dc55b','2026-11-22 15:16:27',4,'REFRESH',1,'2026-11-21 15:16:27'),(349,'6e22b91a-36ec-421c-9b1a-8e691dda853e','2026-11-22 15:17:58',269,'REFRESH',1,'2026-11-21 15:17:58'),(350,'0e298c97-d09c-448f-9d8f-4e3589228feb','2026-11-22 15:19:29',4,'REFRESH',1,'2026-11-21 15:19:29'),(351,'2ae6348c-73ff-4879-800c-130294afbb68','2026-11-22 15:22:14',269,'REFRESH',1,'2026-11-21 15:22:14'),(352,'09566629-a20e-4174-b3cf-e37151fe96c8','2026-11-22 15:29:41',269,'REFRESH',1,'2026-11-21 15:29:41'),(353,'f52ca213-6d20-40e7-85ee-943a4ce7a243','2026-11-22 17:58:51',4,'REFRESH',1,'2026-11-21 17:58:51'),(354,'e29fab37-950b-439d-9780-e5412b42c654','2026-11-22 18:00:40',4,'REFRESH',1,'2026-11-21 18:00:40'),(355,'78102e17-6329-418b-9504-231fe52c0f72','2026-11-22 18:34:41',4,'REFRESH',1,'2026-11-21 18:34:41'),(356,'b07aa560-0626-4bfc-ac31-7da1aeb4349d','2026-11-23 08:01:35',4,'REFRESH',1,'2026-11-22 08:01:35'),(357,'ddc391a0-3587-4e16-aa4e-9b9c6993e324','2026-11-23 08:20:15',4,'REFRESH',1,'2026-11-22 08:20:15'),(358,'10bc29e9-94a2-4d8d-82e2-1cd07a2ff695','2026-11-23 09:18:07',4,'REFRESH',1,'2026-11-22 09:18:07'),(359,'9f3eb96e-8e45-4819-b89f-d4cb81f28def','2026-11-23 09:34:22',4,'REFRESH',1,'2026-11-22 09:34:22'),(360,'a1da8922-2b1a-46a9-ba25-7f65e4c05c00','2026-11-23 09:41:58',4,'REFRESH',1,'2026-11-22 09:41:58'),(361,'077d1959-b6fe-4181-a8ff-429b4f9bf44a','2026-11-23 09:49:52',4,'REFRESH',1,'2026-11-22 09:49:52'),(362,'0057bba8-686b-400a-861e-0504448b1a38','2026-11-23 10:23:03',5,'REFRESH',1,'2026-11-22 10:23:03'),(363,'78fbb3e9-3576-43da-999a-344a17134eae','2026-11-23 10:23:18',5,'REFRESH',1,'2026-11-22 10:23:18'),(364,'48c333b6-1156-49a0-ba20-2c1a311ff29b','2026-11-23 10:24:21',5,'REFRESH',1,'2026-11-22 10:24:21'),(365,'7134ef52-811a-467e-a7f1-522a11ad66a3','2026-11-23 10:24:27',4,'REFRESH',1,'2026-11-22 10:24:27'),(366,'935f48e4-9a1d-46d9-a2ae-f67d9a12caa5','2026-11-23 10:46:28',4,'REFRESH',1,'2026-11-22 10:46:28'),(367,'72ff9e11-8e4e-4c47-bfa8-534d912e60ee','2026-11-23 11:01:57',4,'REFRESH',1,'2026-11-22 11:01:57'),(368,'83b537dd-3f57-4a49-b61b-d2e431c5e319','2026-11-23 11:05:01',4,'REFRESH',1,'2026-11-22 11:05:01'),(369,'5caac404-798b-4b0d-bd83-a9bebd4b8a41','2026-11-23 11:20:09',4,'REFRESH',1,'2026-11-22 11:20:09'),(370,'02cb2c2c-d097-49d5-8d37-0c74162a4782','2026-11-23 11:47:56',4,'REFRESH',1,'2026-11-22 11:47:56'),(371,'9ee307ad-554d-40ad-8f6c-a2c47435e77f','2026-11-23 12:06:23',4,'REFRESH',1,'2026-11-22 12:06:23'),(372,'d7ce09f4-0ed6-4db0-b74f-0a4ea3b6c6bb','2026-11-23 12:06:32',269,'REFRESH',1,'2026-11-22 12:06:32'),(373,'36680fcd-4c05-40b0-8337-c96bf127fcb3','2026-11-23 12:33:44',4,'REFRESH',1,'2026-11-22 12:33:44'),(374,'dc8ee9b3-df8a-4ecc-b4ec-4d18e7a41e8c','2026-11-23 12:43:07',269,'REFRESH',1,'2026-11-22 12:43:07'),(375,'9ecf19cf-652a-4853-b7e5-8f1e993b5b58','2026-11-23 12:43:11',4,'REFRESH',1,'2026-11-22 12:43:11'),(376,'ab8c0fc4-9371-4b83-a8d0-f30ec0bbc9ac','2026-11-23 13:22:58',269,'REFRESH',0,'2026-11-22 13:22:58'),(377,'ad87ebe3-84f0-489e-b238-9d50d1f6834f','2026-11-23 13:23:39',4,'REFRESH',1,'2026-11-22 13:23:39'),(378,'1eb2abb5-6e10-4197-9825-2d22fe6dadd3','2026-11-23 15:48:11',4,'REFRESH',1,'2026-11-22 15:48:11'),(379,'3eeb90a1-9970-4ae8-8612-43860cac3552','2026-11-23 16:13:14',4,'REFRESH',1,'2026-11-22 16:13:14'),(380,'7215a4d1-a128-4331-add0-4e295dd3aecd','2026-11-24 23:02:01',4,'REFRESH',1,'2026-11-23 23:02:01'),(381,'5bc93333-91a5-44c2-89a4-1bc621fdd92b','2026-11-24 23:04:19',5,'REFRESH',1,'2026-11-23 23:04:19'),(382,'15a83b7c-8dea-4ea2-89a4-6a6224e7b62e','2026-11-25 00:08:35',4,'REFRESH',1,'2026-11-24 00:08:35'),(383,'6d29639a-a21e-4474-a454-4bdf43fb340d','2026-11-25 00:33:55',4,'REFRESH',1,'2026-11-24 00:33:55'),(384,'52d9f875-141a-4c63-ae78-12f581491e37','2026-11-25 00:56:21',4,'REFRESH',1,'2026-11-24 00:56:21'),(385,'41e80d11-6522-4397-b536-ad82c13f1c8d','2026-11-25 01:12:39',4,'REFRESH',1,'2026-11-24 01:12:39'),(386,'ef30f4d4-3b7d-47f9-a06f-cd30eed032ae','2026-11-25 01:19:51',4,'REFRESH',1,'2026-11-24 01:19:51'),(387,'6a8f41e0-f26d-4ce2-9162-f3ffd9c1d3d0','2026-11-25 01:33:02',4,'REFRESH',1,'2026-11-24 01:33:02'),(388,'6e3584c2-5317-4b5e-9ed2-0826ae1175d7','2026-11-25 02:04:06',4,'REFRESH',1,'2026-11-24 02:04:06'),(389,'a0a1bfe9-f09b-4721-9258-f01c9724612c','2026-11-25 02:14:42',4,'REFRESH',1,'2026-11-24 02:14:42'),(390,'7292f276-a6c1-4cc5-9a27-07c1d360df15','2026-11-26 08:48:13',4,'REFRESH',1,'2026-11-25 08:48:13'),(391,'c3ffa68f-f4c3-4d86-930b-02b939e828f3','2026-11-26 08:55:04',4,'REFRESH',1,'2026-11-25 08:55:04'),(392,'f4638bc7-ed7d-4c0e-8f2b-8ff4a7ec1f72','2026-11-26 08:56:48',4,'REFRESH',1,'2026-11-25 08:56:48'),(393,'d98ba249-687d-4bcc-8b9d-864a14bab035','2026-11-26 09:05:18',4,'REFRESH',1,'2026-11-25 09:05:18'),(394,'a4f10a50-2ab9-408f-8219-81e8190d7234','2026-11-26 09:10:18',4,'REFRESH',1,'2026-11-25 09:10:18'),(395,'1476618d-d8ad-40ad-bdde-943af550a8d0','2026-11-26 09:21:28',4,'REFRESH',1,'2026-11-25 09:21:28'),(396,'c81e3d85-21f2-4e4f-9f89-6734ecf967f2','2026-11-26 10:18:49',4,'REFRESH',1,'2026-11-25 10:18:49'),(397,'68b9b21e-82a5-44a7-b4ab-dc2f9ac03d8c','2026-11-26 14:36:45',4,'REFRESH',1,'2026-11-25 14:36:45'),(398,'58e5054e-0b50-4bdc-88d0-95076056683e','2026-11-26 14:38:12',4,'REFRESH',1,'2026-11-25 14:38:12'),(399,'52dbfe4f-bb5b-4148-b536-b935a0b750ca','2026-11-26 14:50:36',4,'REFRESH',1,'2026-11-25 14:50:36'),(400,'b22db160-5fb1-45d0-bb21-e84cacd1746f','2026-11-26 15:52:10',4,'REFRESH',1,'2026-11-25 15:52:10'),(401,'948189fe-b908-4dd3-9ae0-773b41b8e2d0','2026-11-26 15:55:24',4,'REFRESH',1,'2026-11-25 15:55:24'),(402,'667a3010-dc26-4fc4-9c4b-b137413968db','2026-11-26 16:03:40',4,'REFRESH',1,'2026-11-25 16:03:40'),(403,'94ba1995-7e8d-48b0-bad3-bce2329df835','2026-11-26 16:12:36',4,'REFRESH',1,'2026-11-25 16:12:36'),(404,'c9a2c0b7-223e-40e6-95fe-8585f946ea30','2026-11-26 16:14:20',4,'REFRESH',1,'2026-11-25 16:14:20'),(405,'8d8465fd-73f8-4019-9542-8d76cb5f0cad','2026-11-26 16:29:15',5,'REFRESH',1,'2026-11-25 16:29:15'),(406,'b44db977-2fe8-4e34-bd6a-fec3d2c76c40','2026-11-26 16:29:52',4,'REFRESH',1,'2026-11-25 16:29:52'),(407,'96ef16db-c98e-48d0-91ed-9cba34d88af5','2026-11-26 16:29:58',5,'REFRESH',1,'2026-11-25 16:29:58'),(408,'00d480cc-4bf3-475f-829d-0d65fbf9f7b0','2026-11-26 16:31:10',4,'REFRESH',1,'2026-11-25 16:31:10'),(409,'51f75ba5-ba16-4e04-809e-752959cbaedc','2026-11-26 16:35:35',4,'REFRESH',1,'2026-11-25 16:35:35'),(410,'b1fcea61-efb3-49c7-b07f-c7ec6c2e9f43','2026-11-26 16:43:34',4,'REFRESH',1,'2026-11-25 16:43:34'),(411,'c10fb0e8-76b0-482b-b9b8-fab61b64a4b4','2026-11-26 21:48:23',4,'REFRESH',1,'2026-11-25 21:48:23'),(412,'6495a175-c0d4-4d73-acaf-00bffa3efd5d','2026-11-26 22:26:39',4,'REFRESH',1,'2026-11-25 22:26:39'),(413,'04a09365-7df5-4449-9e83-8cac32dc297e','2026-11-26 23:05:56',5,'REFRESH',1,'2026-11-25 23:05:56'),(414,'c8c2e53a-1d37-4998-a5a5-bccc23574b94','2026-11-26 23:08:31',5,'REFRESH',1,'2026-11-25 23:08:31'),(415,'e0bf4bce-a135-4bf3-ace5-13ab0d9a2725','2026-11-26 23:13:43',5,'REFRESH',1,'2026-11-25 23:13:43'),(416,'2ef18072-752a-4ea6-a995-d29d552dcbb5','2026-11-26 23:14:42',203,'REFRESH',1,'2026-11-25 23:14:42'),(417,'9ea0d257-0f89-45fc-8d8c-3a40dfe9e049','2026-11-26 23:18:43',203,'REFRESH',1,'2026-11-25 23:18:43'),(418,'aa515f90-6c0d-4ac7-afa9-104f79c8f292','2026-11-26 23:19:28',5,'REFRESH',1,'2026-11-25 23:19:28'),(419,'fd7ac339-21c2-43bc-8c69-de0d8b8e6307','2026-11-26 23:21:59',5,'REFRESH',1,'2026-11-25 23:21:59'),(420,'1f192484-1f8b-4c43-9086-f2f7fb1e644f','2026-11-26 23:22:03',5,'REFRESH',1,'2026-11-25 23:22:03'),(421,'f2d7652c-9db5-4907-8aba-f7ed7225b7e1','2026-11-26 23:22:39',5,'REFRESH',1,'2026-11-25 23:22:39'),(422,'87fa3631-11a0-44e2-940a-ee0656e87254','2026-11-26 23:23:11',203,'REFRESH',1,'2026-11-25 23:23:11'),(423,'73b7402d-fc03-405f-abf3-ebb70b9c2546','2026-11-26 23:23:18',5,'REFRESH',1,'2026-11-25 23:23:18'),(424,'a8b09e77-3d57-40f5-af76-5c605038ff3d','2026-11-27 09:08:52',4,'REFRESH',1,'2026-11-26 09:08:52'),(425,'15d80dfe-75b1-4498-8a1b-70007cc74f42','2026-11-27 09:33:52',4,'REFRESH',1,'2026-11-26 09:33:52'),(426,'59cd0ecf-c9e8-48f2-bbee-db8dcb0fa217','2026-11-27 10:25:23',4,'REFRESH',1,'2026-11-26 10:25:23'),(427,'b720b5f8-7963-4057-80f6-75aca40ab429','2026-11-27 10:50:07',4,'REFRESH',1,'2026-11-26 10:50:07'),(428,'584293c0-2a04-4555-9e8f-c99c289afdc1','2026-11-28 15:19:42',4,'REFRESH',1,'2026-11-27 15:19:42'),(429,'765d7b0c-ea24-4650-a32a-d8c07beefb82','2026-11-28 16:38:35',4,'REFRESH',1,'2026-11-27 16:38:35'),(430,'fc56a694-aa7f-4505-ba70-553d5f00ab7b','2026-11-29 11:22:57',4,'REFRESH',1,'2026-11-28 11:22:57'),(431,'cdeb7fe2-51d4-431e-a179-7cde40bfbb19','2026-11-29 14:40:49',4,'REFRESH',1,'2026-11-28 14:40:49'),(432,'a0317ef6-47e5-4bec-87a8-dda64239a0ed','2026-11-29 16:05:54',4,'REFRESH',1,'2026-11-28 16:05:54'),(433,'72b08d89-ad42-4738-ab80-8aeecf1fd84b','2026-11-29 16:07:57',161,'REFRESH',0,'2026-11-28 16:07:57'),(434,'2d163c09-5911-4d6c-b0e7-2258a658f55b','2026-11-29 16:09:59',4,'REFRESH',1,'2026-11-28 16:09:59'),(435,'c263d3b0-58bd-4cb1-8da8-589d8396fb05','2026-11-29 16:24:31',1,'REFRESH',1,'2026-11-28 16:24:31'),(436,'7be640a8-ef58-42d4-b4c7-e21a2fd0e286','2026-11-29 16:24:49',1,'REFRESH',1,'2026-11-28 16:24:49'),(437,'25e449e8-48fd-4bd4-93ff-c8299dce06f2','2026-11-29 16:25:32',1,'REFRESH',1,'2026-11-28 16:25:32'),(438,'924d2316-4791-413c-b04d-98087241932c','2026-11-29 16:25:35',281,'REFRESH',1,'2026-11-28 16:25:35'),(439,'489e5db3-e12c-43c1-9ca7-8a4d4fea3c41','2026-11-29 16:25:35',285,'REFRESH',1,'2026-11-28 16:25:35'),(440,'e0e02a28-5f6b-453e-90ed-37ab6ac15ac1','2026-11-29 16:25:36',286,'REFRESH',1,'2026-11-28 16:25:36'),(441,'b403636b-5bdc-4143-8771-eee20586b31b','2026-11-29 16:27:33',1,'REFRESH',1,'2026-11-28 16:27:33'),(442,'eff5b15e-a632-413f-adb7-bc01249b5eca','2026-11-29 16:28:41',285,'REFRESH',1,'2026-11-28 16:28:41'),(443,'f54d79ac-4ddd-44be-a314-944cc4c6c1e3','2026-11-29 16:28:42',281,'REFRESH',1,'2026-11-28 16:28:42'),(444,'d03e7d07-326e-4f42-8cd9-788f81b240b8','2026-11-29 16:28:42',282,'REFRESH',1,'2026-11-28 16:28:42'),(445,'fa902d2d-27f1-4eeb-81e2-1ec8b0794c1b','2026-11-29 16:28:42',283,'REFRESH',1,'2026-11-28 16:28:42'),(446,'551ea01f-fc4f-4d63-87a4-b2af7e6768d7','2026-11-29 16:28:43',284,'REFRESH',1,'2026-11-28 16:28:43'),(447,'eb548930-2ce6-49b3-a114-04b5b14470db','2026-11-29 16:28:43',286,'REFRESH',1,'2026-11-28 16:28:43'),(448,'aa8398a5-f2c0-4955-89dd-a57e3fcdb7d1','2026-11-29 16:29:25',285,'REFRESH',1,'2026-11-28 16:29:25'),(449,'3f37c0fc-f3c5-4a9e-a09c-24cadf9ae6f5','2026-11-29 16:29:26',281,'REFRESH',1,'2026-11-28 16:29:26'),(450,'33262405-9bda-4f6c-8970-ef60507f7ce6','2026-11-29 16:29:27',282,'REFRESH',1,'2026-11-28 16:29:27'),(451,'c3a29ca5-2fa9-4a81-adbf-e33aebd228cd','2026-11-29 16:29:27',283,'REFRESH',1,'2026-11-28 16:29:27'),(452,'08590a07-af55-47ce-a7c4-da4a5d7289c1','2026-11-29 16:29:28',284,'REFRESH',1,'2026-11-28 16:29:28'),(453,'69eb32cb-e26c-40cb-85e9-540fd6f4ddae','2026-11-29 16:29:28',286,'REFRESH',1,'2026-11-28 16:29:28'),(454,'bb533027-ec03-4f62-bc49-10cd28d0d2bf','2026-11-29 16:30:37',1,'REFRESH',1,'2026-11-28 16:30:37'),(455,'051f9d9a-c579-410f-b8b7-063190f3a52b','2026-11-29 16:30:38',281,'REFRESH',1,'2026-11-28 16:30:38'),(456,'6d5d94c0-1d3a-4bd7-83dd-d9452892cce2','2026-11-29 16:30:39',282,'REFRESH',1,'2026-11-28 16:30:39'),(457,'4ee46f6c-a1ff-4409-ab9d-0acef189de25','2026-11-29 16:30:39',283,'REFRESH',0,'2026-11-28 16:30:39'),(458,'ffc9d3cd-1e6d-4a54-a494-ee6a049d9617','2026-11-29 16:30:40',284,'REFRESH',0,'2026-11-28 16:30:40'),(459,'a7d34f9a-164e-4b75-83a7-3675c3797b74','2026-11-29 16:30:41',286,'REFRESH',1,'2026-11-28 16:30:41'),(460,'ec90ca2c-4e14-4d79-bfc0-1a9d857c1e90','2026-11-29 16:30:42',281,'REFRESH',1,'2026-11-28 16:30:42'),(461,'19e3cd38-3161-4c98-be57-be72405dd946','2026-11-29 16:31:01',282,'REFRESH',0,'2026-11-28 16:31:01'),(462,'fb55f2bd-4f39-4305-857c-c72a40d4ed02','2026-11-29 16:31:06',281,'REFRESH',1,'2026-11-28 16:31:06'),(463,'40382aa2-7c86-4b32-b19b-d1287ab6b606','2026-11-29 16:31:44',285,'REFRESH',1,'2026-11-28 16:31:44'),(464,'c8ffbb28-119d-47da-bbb0-06c936bf1a8f','2026-11-29 16:32:44',287,'REFRESH',1,'2026-11-28 16:32:44'),(465,'a02c977b-9703-4437-b3ae-363e95bb64ff','2026-11-29 16:35:08',286,'REFRESH',0,'2026-11-28 16:35:08'),(466,'c05231f9-c3de-498c-bc6a-37d3bf9f9d68','2026-11-29 16:36:19',287,'REFRESH',0,'2026-11-28 16:36:19'),(467,'5e074507-a1a6-4356-89f2-f07f752ff7de','2026-11-29 16:38:34',285,'REFRESH',1,'2026-11-28 16:38:34'),(468,'508a483a-4d74-4392-87e9-8e052ec490f8','2026-11-29 16:38:34',288,'REFRESH',1,'2026-11-28 16:38:34'),(469,'777c8371-790e-48f0-a419-f46e98252a5d','2026-11-29 16:38:54',288,'REFRESH',0,'2026-11-28 16:38:54'),(470,'46a1895d-6798-4036-a30e-5942f2a79213','2026-11-29 17:05:46',203,'REFRESH',1,'2026-11-28 17:05:46'),(471,'66a34222-13f5-4d68-883f-4a83cf86a679','2026-11-29 17:22:34',285,'REFRESH',0,'2026-11-28 17:22:34'),(472,'c1685c5b-5d73-46c3-b25c-ac7373891096','2026-11-29 17:23:02',203,'REFRESH',1,'2026-11-28 17:23:02'),(473,'72ae0444-fc32-45f2-8d3e-45bec11c662e','2026-11-29 17:25:04',281,'REFRESH',0,'2026-11-28 17:25:04'),(474,'ff2a15f8-b72c-465d-8b5b-089c9e8eae37','2026-11-29 17:27:56',6,'REFRESH',0,'2026-11-28 17:27:56'),(475,'9fbc1402-61ef-4b5b-aa26-cd754b24c4db','2026-11-29 17:30:29',4,'REFRESH',1,'2026-11-28 17:30:29'),(476,'a41c1720-b2d0-4303-9b7d-3b8215969a3c','2026-11-29 17:32:27',4,'REFRESH',1,'2026-11-28 17:32:27'),(477,'62b4d32c-7811-4913-905b-0e9b1ed40b2d','2026-11-29 17:32:38',203,'REFRESH',0,'2026-11-28 17:32:38'),(478,'1aadee49-6b9c-4ad2-8628-c11abf179a5a','2026-11-29 18:14:49',1,'REFRESH',1,'2026-11-28 18:14:49'),(479,'bcaed432-637d-435f-8616-861de330ec73','2026-11-29 18:18:49',1,'REFRESH',0,'2026-11-28 18:18:49'),(480,'aa1ce2df-a04b-44af-9a81-1e801749c79d','2026-11-29 20:18:00',4,'REFRESH',1,'2026-11-28 20:18:00'),(481,'ceebae1b-c6a0-424a-beaf-ad6817087461','2026-11-29 21:30:56',4,'REFRESH',1,'2026-11-28 21:30:56'),(482,'1386875d-e694-4bbd-b637-1175cdf28ba0','2026-11-29 21:43:41',289,'REFRESH',1,'2026-11-28 21:43:41'),(483,'e322462b-d8c9-4faa-a371-84799a088f52','2026-11-29 21:43:48',289,'REFRESH',1,'2026-11-28 21:43:48'),(484,'199ea468-9186-49c7-bdac-a192cd4db91e','2026-11-29 21:45:06',4,'REFRESH',1,'2026-11-28 21:45:06'),(485,'2a82df0b-a59d-45cc-82b9-b1eb2a01af88','2026-11-29 21:45:48',289,'REFRESH',0,'2026-11-28 21:45:48'),(486,'9968fcb2-a0cc-464a-9915-9954a1e55ef1','2026-11-29 21:46:31',4,'REFRESH',1,'2026-11-28 21:46:31'),(487,'a95df524-4035-4a16-9030-790e5ecf6694','2026-11-29 22:10:31',4,'REFRESH',1,'2026-11-28 22:10:31'),(488,'5490af08-f53d-43e4-9a6a-99e83a487488','2026-11-29 22:12:04',5,'REFRESH',0,'2026-11-28 22:12:04'),(489,'f302683a-3acd-42d4-8002-1b451305250b','2026-11-29 22:13:07',4,'REFRESH',1,'2026-11-28 22:13:07'),(490,'799103c0-4282-4110-bee7-0e0b61f6f6c8','2026-11-30 18:24:27',4,'REFRESH',1,'2026-11-29 18:24:27'),(491,'ab6f9ea2-ae6d-4b69-bb88-e283a488e9f1','2026-11-30 21:32:26',4,'REFRESH',0,'2026-11-29 21:32:26');
/*!40000 ALTER TABLE `token` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `treatment_plan_installments`
--

DROP TABLE IF EXISTS `treatment_plan_installments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `treatment_plan_installments` (
  `installment_id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `expected_amount` decimal(15,2) NOT NULL,
  `expected_date` date DEFAULT NULL,
  `installment_order` int NOT NULL,
  `notes` varchar(500) DEFAULT NULL,
  `paid_amount` decimal(15,2) NOT NULL,
  `phase_name` varchar(150) NOT NULL,
  `reminded` bit(1) DEFAULT NULL,
  `reminded_at` datetime(6) DEFAULT NULL,
  `status` enum('OVERDUE','PAID','PARTIAL','PENDING') NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `plan_id` bigint NOT NULL,
  `stage_id` bigint DEFAULT NULL,
  PRIMARY KEY (`installment_id`),
  KEY `idx_tpi_plan` (`plan_id`),
  KEY `idx_tpi_date_status` (`expected_date`,`status`),
  KEY `FK82h1p9gxowtokbueaivmgehn8` (`stage_id`),
  CONSTRAINT `FK82h1p9gxowtokbueaivmgehn8` FOREIGN KEY (`stage_id`) REFERENCES `treatment_plan_stages` (`stage_id`),
  CONSTRAINT `FKijn87jh25v9bl7n3c1hk763a1` FOREIGN KEY (`plan_id`) REFERENCES `treatment_plans` (`plan_id`)
) ENGINE=InnoDB AUTO_INCREMENT=28 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `treatment_plan_installments`
--

LOCK TABLES `treatment_plan_installments` WRITE;
/*!40000 ALTER TABLE `treatment_plan_installments` DISABLE KEYS */;
INSERT INTO `treatment_plan_installments` VALUES (11,'2026-11-15 14:33:35.586473',10000000.00,'2026-11-14',1,'Khởi đầu điều trị | nhắc hẹn dt',0.00,'Đợt 1: Đóng ban đầu (Gắn mắc cài / Bắt đầu)',_binary '','2026-11-19 14:11:31.418775','OVERDUE','2026-11-19 14:11:31.418775',20,NULL),(12,'2026-11-15 14:33:35.590808',5000000.00,'2027-01-14',2,'Tái khám định kỳ theo kế hoạch',0.00,'Đợt 2: Tái khám siết răng / theo dõi tháng 1',_binary '\0',NULL,'PENDING','2026-11-15 14:33:35.590808',20,NULL),(13,'2026-11-15 14:33:35.590808',5000000.00,'2027-03-14',3,'Tái khám định kỳ theo kế hoạch',0.00,'Đợt 3: Tái khám siết răng / theo dõi tháng 2',_binary '\0',NULL,'PENDING','2026-11-15 14:33:35.590808',20,NULL),(14,'2026-11-15 14:33:35.591809',5000000.00,'2027-05-14',4,'Tái khám định kỳ theo kế hoạch',0.00,'Đợt 4: Tái khám siết răng / theo dõi tháng 3',_binary '\0',NULL,'PENDING','2026-11-15 14:33:35.591809',20,NULL),(15,'2026-11-15 14:33:35.591809',10000000.00,'2027-06-14',5,'',0.00,'Đợt 5: Thanh toán bổ sung',_binary '\0',NULL,'PENDING','2026-11-15 14:33:35.592808',20,NULL),(16,'2026-11-16 20:28:50.710508',1000000.00,'2026-11-14',1,'',1000000.00,'Đợt 1: Đóng ban đầu (Gắn mắc cài / Bắt đầu)',_binary '\0',NULL,'PAID','2026-11-16 20:28:50.710508',11,NULL),(17,'2026-11-16 20:28:50.713500',250000.00,'2027-01-14',2,'',250000.00,'Đợt 2: Tái khám siết răng tháng 1',_binary '\0',NULL,'PAID','2026-11-16 20:28:50.713500',11,NULL),(18,'2026-11-26 10:02:48.925218',5000000.00,'2026-11-26',1,'',0.00,'Đợt 1: Đóng ban đầu (Gắn mắc cài / Bắt đầu)',_binary '\0',NULL,'PENDING','2026-11-26 10:02:48.925218',28,NULL),(19,'2026-11-26 10:02:48.930154',2761111.00,'2026-12-26',2,'',0.00,'Đợt 2: Tái khám siết răng tháng 1',_binary '\0',NULL,'PENDING','2026-11-26 10:02:48.930154',28,NULL),(20,'2026-11-26 10:02:48.931146',2761111.00,'2027-01-26',3,'',0.00,'Đợt 3: Tái khám siết răng tháng 2',_binary '\0',NULL,'PENDING','2026-11-26 10:02:48.931146',28,NULL),(21,'2026-11-26 10:02:48.932145',2761111.00,'2027-02-26',4,'',0.00,'Đợt 4: Tái khám siết răng tháng 3',_binary '\0',NULL,'PENDING','2026-11-26 10:02:48.932145',28,NULL),(22,'2026-11-26 10:02:48.933155',2761111.00,'2027-03-26',5,'',0.00,'Đợt 5: Tái khám siết răng tháng 4',_binary '\0',NULL,'PENDING','2026-11-26 10:02:48.933155',28,NULL),(23,'2026-11-26 10:02:48.935160',2761111.00,'2027-04-26',6,'',0.00,'Đợt 6: Tái khám siết răng tháng 5',_binary '\0',NULL,'PENDING','2026-11-26 10:02:48.935160',28,NULL),(24,'2026-11-26 10:02:48.935160',2761111.00,'2027-05-26',7,'',0.00,'Đợt 7: Tái khám siết răng tháng 6',_binary '\0',NULL,'PENDING','2026-11-26 10:02:48.935160',28,NULL),(25,'2026-11-26 10:02:48.936168',2761111.00,'2027-06-26',8,'',0.00,'Đợt 8: Tái khám siết răng tháng 7',_binary '\0',NULL,'PENDING','2026-11-26 10:02:48.936168',28,NULL),(26,'2026-11-26 10:02:48.936679',2761111.00,'2027-07-26',9,'',0.00,'Đợt 9: Tái khám siết răng tháng 8',_binary '\0',NULL,'PENDING','2026-11-26 10:02:48.936679',28,NULL),(27,'2026-11-26 10:02:48.936679',2761112.00,'2027-08-26',10,'',0.00,'Đợt 10: Tái khám siết răng tháng 9',_binary '\0',NULL,'PENDING','2026-11-26 10:02:48.936679',28,NULL);
/*!40000 ALTER TABLE `treatment_plan_installments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `treatment_plan_items`
--

DROP TABLE IF EXISTS `treatment_plan_items`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `treatment_plan_items` (
  `plan_item_id` bigint NOT NULL AUTO_INCREMENT,
  `stage_id` bigint NOT NULL,
  `plan_id` bigint NOT NULL,
  `service_id` bigint NOT NULL,
  `tooth_numbers` varchar(50) DEFAULT NULL,
  `quantity` decimal(5,2) NOT NULL DEFAULT '1.00',
  `estimated_price` decimal(15,2) NOT NULL DEFAULT '0.00',
  `status` enum('CANCELLED','COMPLETED','IN_PROGRESS','PLANNED') NOT NULL,
  `completed_at` datetime(6) DEFAULT NULL,
  `step_name` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`plan_item_id`),
  KEY `fk_tpi_stage` (`stage_id`),
  KEY `fk_tpi_plan` (`plan_id`),
  KEY `fk_tpi_svc` (`service_id`),
  CONSTRAINT `fk_tpi_plan` FOREIGN KEY (`plan_id`) REFERENCES `treatment_plans` (`plan_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_tpi_stage` FOREIGN KEY (`stage_id`) REFERENCES `treatment_plan_stages` (`stage_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_tpi_svc` FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`) ON DELETE RESTRICT
) ENGINE=InnoDB AUTO_INCREMENT=142 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `treatment_plan_items`
--

LOCK TABLES `treatment_plan_items` WRITE;
/*!40000 ALTER TABLE `treatment_plan_items` DISABLE KEYS */;
INSERT INTO `treatment_plan_items` VALUES (5,5,2,5,'Toàn hàm',16.00,10000.00,'PLANNED',NULL,NULL),(6,6,2,5,'Toàn hàm',16.00,10000.00,'COMPLETED','2026-11-03 17:59:10.102642',NULL),(7,7,5,12,'Toàn hàm, 16, 17, 15, 22, 21, 18',17.00,150000.00,'COMPLETED','2026-11-08 16:14:45.345271',NULL),(8,8,5,12,'22, 23, 24',17.00,150000.00,'PLANNED',NULL,NULL),(9,9,5,12,'26, 27, 28',17.00,150000.00,'PLANNED',NULL,NULL),(10,10,5,12,'11, 12, 13, 14',17.00,150000.00,'PLANNED',NULL,NULL),(11,11,6,9,'Toàn hàm, 11, 12, 13, 14, 15, 16, 17, 18',1.00,500000.00,'COMPLETED','2026-11-06 18:58:58.138164',NULL),(12,12,6,9,'Toàn hàm, 18, 14, 15, 16',5.00,500000.00,'COMPLETED','2026-11-08 16:31:08.178173',NULL),(13,13,7,5,'Toàn hàm',1.00,10000.00,'COMPLETED','2026-11-08 16:31:55.892563',NULL),(14,14,7,5,'Toàn hàm',1.00,10000.00,'COMPLETED','2026-11-08 16:31:56.642951',NULL),(15,15,7,12,'Toàn hàm',1.00,150000.00,'PLANNED',NULL,NULL),(16,16,8,9,'Toàn hàm',1.00,500000.00,'COMPLETED','2026-11-06 20:03:47.193870',NULL),(17,17,8,9,'Toàn hàm',1.00,500000.00,'COMPLETED','2026-11-06 20:06:57.063654',NULL),(18,18,8,9,'18',1.00,500000.00,'COMPLETED','2026-11-06 20:06:57.651928',NULL),(19,19,9,9,'Toàn hàm',1.00,500000.00,'PLANNED',NULL,NULL),(20,20,9,9,'Toàn hàm',1.00,500000.00,'PLANNED',NULL,NULL),(21,21,10,5,'Toàn hàm',1.00,5000.00,'COMPLETED','2026-11-08 22:19:12.108414','Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding'),(22,21,10,5,'Toàn hàm',1.00,5000.00,'COMPLETED','2026-11-08 22:19:12.663261','Đắp Composite thẩm mỹ & Đánh bóng hoàn tất'),(23,22,10,5,'14',1.00,40000.00,'PLANNED',NULL,'Kiểm tra khớp cắn và đánh bóng hoàn tất'),(24,23,10,5,'14',1.00,300000.00,'PLANNED',NULL,'nhổ răng số 4 hàm trên'),(25,24,10,5,'14',1.00,450000.00,'PLANNED',NULL,'nhổ răng số 4 hàm dứoi'),(26,25,11,10,'Toàn hàm, 41',2.00,100000.00,'COMPLETED','2026-11-08 22:38:18.985239','Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding'),(27,25,11,10,'Toàn hàm, 41',1.00,100000.00,'COMPLETED','2026-11-08 22:38:19.299737','nhổ răng số 1'),(28,26,11,10,'43, 44',2.00,100000.00,'COMPLETED','2026-11-09 22:52:15.956777','nhổ răng số 2'),(29,27,11,10,'45, 46',2.00,110000.00,'COMPLETED','2026-11-09 22:53:08.031330','nhổ răng số 3'),(30,28,11,10,'47, 48',2.00,120000.00,'COMPLETED','2026-11-14 17:29:42.981826','nhổ răng số 4'),(31,29,11,10,'47',1.00,110000.00,'COMPLETED','2026-11-14 17:29:43.388048','nhổ răng số 5'),(32,30,11,10,'48',1.00,180000.00,'COMPLETED','2026-11-14 17:29:43.919214','nhổ răng số 6'),(33,31,12,5,'Toàn hàm',1.00,5000.00,'PLANNED',NULL,'Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding'),(34,31,12,5,'Toàn hàm',2.00,5000.00,'PLANNED',NULL,'Đắp Composite thẩm mỹ & Đánh bóng hoàn tất'),(35,32,12,5,'17, 18',2.00,10000.00,'PLANNED',NULL,'Đắp Composite từng lớp và quang trùng hợp'),(36,33,13,7,'17, 18',2.00,30000.00,'COMPLETED','2026-11-09 22:25:08.417777','Sửa soạn xoang hàn, xử lý men ngà Etching & Bonding'),(37,33,13,7,'17, 18',2.00,40000.00,'COMPLETED','2026-11-09 22:25:08.852469','Đắp Composite thẩm mỹ & Đánh bóng hoàn tất'),(38,34,13,7,'17, 18',2.00,125000.00,'COMPLETED','2026-11-09 22:25:09.299632','Xử lý bề mặt men ngà (Etching & Bonding)'),(39,35,13,7,'17, 18',2.00,400000.00,'PLANNED',NULL,'Kiểm tra khớp cắn và đánh bóng hoàn tất'),(40,36,14,19,'48',1.00,2500000.00,'COMPLETED',NULL,'Nhổ răng khôn R48'),(51,45,20,29,'Toàn hàm',1.00,5000000.00,'COMPLETED','2026-11-15 14:23:11.867474','vệ sinh răng miệng'),(52,45,20,29,'Toàn hàm',1.00,5000000.00,'COMPLETED','2026-11-15 14:23:12.460844','tư vấn'),(62,46,20,29,'Toàn hàm',1.00,5000000.00,'COMPLETED','2026-11-18 21:28:37.568627','niềng 1'),(63,46,20,29,'Toàn hàm',1.00,10000000.00,'COMPLETED','2026-11-18 21:28:39.754761','Thủ thuật bổ sung'),(64,47,20,29,'Toàn hàm',1.00,5000000.00,'PLANNED',NULL,'niềng 2'),(65,48,20,29,'Toàn hàm',1.00,5000000.00,'PLANNED',NULL,'niềng 3'),(66,49,21,19,'18',1.00,1250000.00,'PLANNED',NULL,'Chụp X-quang & Đánh giá chân răng'),(67,49,21,19,'18',1.00,1250000.00,'PLANNED',NULL,'Tiểu phẫu nhổ răng & Khâu vạt'),(68,50,22,21,'Toàn hàm',1.00,8000000.00,'PLANNED',NULL,'Bước 1: Khám khớp cắn, lấy dấu mẫu hàm & Chụp ảnh chỉnh nha'),(69,50,22,21,'Toàn hàm',1.00,8000000.00,'PLANNED',NULL,'Bước 2: Đọc phim Panorama / Cephalo chỉnh nha'),(70,50,22,21,'Toàn hàm',1.00,8000000.00,'PLANNED',NULL,'Bước 3: Gắn mắc cài & Đi dây cung khởi tạo'),(71,50,22,21,'Toàn hàm',1.00,8000000.00,'PLANNED',NULL,'Bước 4: Tái khám điều chỉnh lực & Hoàn tất tháo mắc cài'),(75,51,23,20,'Toàn hàm',1.00,500000.00,'COMPLETED','2026-11-22 10:07:41.626330','Khám lâm sàng cùi răng'),(76,51,23,20,'Toàn hàm',1.00,500000.00,'COMPLETED','2026-11-22 10:08:24.954624','X-quang kiểm tra mô quanh chóp'),(77,51,23,20,'Toàn hàm',1.00,2000000.00,'IN_PROGRESS',NULL,'Thử mão'),(78,51,23,20,'Toàn hàm',1.00,1500000.00,'PLANNED',NULL,'Gắn cố định & Dặn dò'),(79,52,24,20,'Toàn hàm',1.00,500000.00,'PLANNED',NULL,'Khám lâm sàng cùi răng'),(80,52,24,20,'Toàn hàm',1.00,500000.00,'PLANNED',NULL,'X-quang kiểm tra mô quanh chóp'),(81,52,24,20,'Toàn hàm',1.00,2000000.00,'PLANNED',NULL,'Thử mão'),(82,52,24,20,'Toàn hàm',1.00,1500000.00,'PLANNED',NULL,'Gắn cố định & Dặn dò'),(83,53,25,20,'Toàn hàm',1.00,500000.00,'COMPLETED','2026-11-22 11:12:10.791256','Khám lâm sàng cùi răng'),(84,53,25,20,'Toàn hàm',1.00,500000.00,'COMPLETED','2026-11-22 11:12:28.744260','X-quang kiểm tra mô quanh chóp'),(85,53,25,20,'Toàn hàm',1.00,2000000.00,'IN_PROGRESS',NULL,'Thử mão'),(86,53,25,20,'Toàn hàm',1.00,1500000.00,'PLANNED',NULL,'Gắn cố định & Dặn dò'),(93,57,27,20,'Toàn hàm',1.00,500000.00,'COMPLETED','2026-11-22 14:03:26.364808','Khám lâm sàng cùi răng'),(94,57,27,20,'Toàn hàm',1.00,500000.00,'COMPLETED','2026-11-22 14:04:28.371601','X-quang kiểm tra mô quanh chóp'),(95,57,27,20,'Toàn hàm',1.00,2000000.00,'IN_PROGRESS',NULL,'Thử mão'),(96,57,27,20,'Toàn hàm',1.00,1500000.00,'PLANNED',NULL,'Gắn cố định & Dặn dò'),(97,58,27,30,'Toàn hàm',1.00,350000.00,'PLANNED',NULL,'Lấy mẫu & ghi nhận chỉ số tiền thủ thuật'),(98,59,27,29,'Toàn hàm',1.00,8333333.00,'PLANNED',NULL,'Khám khớp cắn & lấy dấu mẫu hàm'),(99,59,27,29,'Toàn hàm',1.00,8333333.00,'PLANNED',NULL,'Đọc phim chỉnh nha'),(100,59,27,29,'Toàn hàm',1.00,8333334.00,'PLANNED',NULL,'Gắn khí cụ / mắc cài'),(101,60,28,20,'Toàn hàm',1.00,500000.00,'COMPLETED','2026-11-22 14:18:48.906172','Khám lâm sàng cùi răng'),(102,60,28,20,'Toàn hàm',1.00,500000.00,'COMPLETED','2026-11-22 14:19:26.856659','X-quang kiểm tra mô quanh chóp'),(103,60,28,20,'Toàn hàm',1.00,2000000.00,'IN_PROGRESS',NULL,'Thử mão'),(104,60,28,20,'Toàn hàm',1.00,1500000.00,'PLANNED',NULL,'Gắn cố định & Dặn dò'),(105,61,28,30,'Toàn hàm',1.00,350000.00,'PLANNED',NULL,'Lấy mẫu & ghi nhận chỉ số tiền thủ thuật'),(106,62,28,29,'Toàn hàm',1.00,8333333.00,'PLANNED',NULL,'Khám khớp cắn & lấy dấu mẫu hàm'),(107,62,28,29,'Toàn hàm',1.00,8333333.00,'PLANNED',NULL,'Đọc phim chỉnh nha'),(108,62,28,29,'Toàn hàm',1.00,8333334.00,'PLANNED',NULL,'Gắn khí cụ / mắc cài'),(109,63,29,56,'Toàn hàm',1.00,100000.00,'COMPLETED','2026-11-25 22:57:15.358958','Khám lâm sàng và giải thích'),(110,63,29,56,'Toàn hàm',1.00,100000.00,'COMPLETED','2026-11-25 23:00:00.212495','x-quang'),(111,63,29,56,'Toàn hàm',1.00,100000.00,'COMPLETED','2026-11-25 23:00:12.790298','nhổ răng'),(112,64,29,30,'Toàn hàm',1.00,350000.00,'IN_PROGRESS',NULL,'Lấy mẫu & ghi nhận chỉ số tiền thủ thuật'),(113,65,29,29,'Toàn hàm',1.00,8333333.00,'PLANNED',NULL,'Khám khớp cắn & lấy dấu mẫu hàm'),(114,65,29,29,'Toàn hàm',1.00,8333333.00,'PLANNED',NULL,'Đọc phim chỉnh nha'),(115,65,29,29,'Toàn hàm',1.00,8333334.00,'PLANNED',NULL,'Gắn khí cụ / mắc cài'),(116,66,30,14,'',1.00,150000.00,'COMPLETED',NULL,'Khám & Tư vấn tổng quát'),(117,66,30,15,'',1.00,300000.00,'COMPLETED',NULL,'Lấy cao răng & Đánh bóng siêu âm'),(118,66,30,17,'46',1.00,450000.00,'COMPLETED',NULL,'Trám răng thẩm mỹ Composite 3M'),(119,67,31,14,'',1.00,150000.00,'COMPLETED',NULL,'Khám & Tư vấn tổng quát'),(120,67,31,33,'25',1.00,400000.00,'COMPLETED',NULL,'Điều trị tủy răng 01 chân'),(121,67,31,36,'25',1.00,100000.00,'COMPLETED',NULL,'Hàn răng sâu'),(122,68,32,14,'',1.00,150000.00,'COMPLETED',NULL,'Khám & Tư vấn tổng quát'),(123,68,32,17,'16',1.00,450000.00,'COMPLETED',NULL,'Trám răng thẩm mỹ Composite 3M'),(124,69,33,14,'',1.00,150000.00,'COMPLETED',NULL,'Khám & Tư vấn tổng quát'),(125,69,33,15,'',1.00,300000.00,'COMPLETED',NULL,'Lấy cao răng & Đánh bóng siêu âm'),(126,70,34,14,'',1.00,150000.00,'COMPLETED',NULL,'Khám & Tư vấn tổng quát'),(127,70,34,18,'36',1.00,1800000.00,'COMPLETED',NULL,'Điều trị tủy răng hàm (Nội nha)'),(128,70,34,17,'36',1.00,450000.00,'COMPLETED',NULL,'Trám răng thẩm mỹ Composite 3M'),(129,71,35,12,'Toàn hàm',1.00,75000.00,'PLANNED',NULL,'Lấy sạch cao răng trên và dưới lợi bằng máy siêu âm'),(130,71,35,12,'Toàn hàm',1.00,75000.00,'PLANNED',NULL,'Đánh bóng men răng bằng bột chuyên dụng'),(131,72,35,56,'Toàn hàm',1.00,100000.00,'IN_PROGRESS',NULL,'Khám lâm sàng và giải thích'),(132,72,35,56,'Toàn hàm',1.00,100000.00,'PLANNED',NULL,'x-quang'),(133,72,35,56,'Toàn hàm',1.00,100000.00,'PLANNED',NULL,'nhổ răng'),(134,73,36,33,'Toàn hàm',1.00,400000.00,'PLANNED',NULL,'Điều trị tủy răng 01 chân'),(135,74,37,31,'Toàn hàm',1.00,100000.00,'IN_PROGRESS',NULL,'Khám lâm sàng vùng răng chỉ định'),(136,74,37,31,'Toàn hàm',1.00,100000.00,'PLANNED',NULL,'Khám lâm sàng vùng răng chỉ định'),(137,74,37,31,'Toàn hàm',1.00,100000.00,'PLANNED',NULL,'Thực hiện nhổ răng'),(138,75,37,47,'Toàn hàm',1.00,2500000.00,'PLANNED',NULL,'Chuẩn bị lâm sàng & thực hiện Hàm giả tháo lắp toàn phần nhựa cứng'),(139,75,37,47,'Toàn hàm',1.00,2500000.00,'PLANNED',NULL,'Kiểm tra sau thực hiện & dặn dò bệnh nhân'),(140,76,37,33,'Toàn hàm',1.00,400000.00,'PLANNED',NULL,'Điều trị tủy răng 01 chân'),(141,77,38,31,'Toàn hàm',1.00,300000.00,'IN_PROGRESS',NULL,'nhổ răng khôn');
/*!40000 ALTER TABLE `treatment_plan_items` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `treatment_plan_stages`
--

DROP TABLE IF EXISTS `treatment_plan_stages`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `treatment_plan_stages` (
  `stage_id` bigint NOT NULL AUTO_INCREMENT,
  `plan_id` bigint NOT NULL,
  `stage_order` int NOT NULL,
  `stage_name` varchar(150) NOT NULL,
  `status` enum('COMPLETED','IN_PROGRESS','PENDING','SKIPPED') NOT NULL,
  `completed_at` datetime DEFAULT NULL,
  `description` varchar(500) DEFAULT NULL,
  `expected_end_date` date DEFAULT NULL,
  PRIMARY KEY (`stage_id`),
  UNIQUE KEY `uk_tps` (`plan_id`,`stage_order`),
  CONSTRAINT `fk_tps_plan` FOREIGN KEY (`plan_id`) REFERENCES `treatment_plans` (`plan_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=78 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `treatment_plan_stages`
--

LOCK TABLES `treatment_plan_stages` WRITE;
/*!40000 ALTER TABLE `treatment_plan_stages` DISABLE KEYS */;
INSERT INTO `treatment_plan_stages` VALUES (5,2,1,'[CĐ #1] Chụp phim & Phẫu thuật nhổ răng khôn máy Piezotome','PENDING',NULL,'Điều trị chẩn đoán: [K01.1] Răng khôn mọc kẹt / mọc ngầm','2026-11-02'),(6,2,2,'[CĐ #1] Tái khám kiểm tra lành thương & Cắt chỉ','COMPLETED','2026-11-03 17:59:10','Điều trị chẩn đoán: [K01.1] Răng khôn mọc kẹt / mọc ngầm','2026-11-09'),(7,5,1,'[CĐ #1] Cạo vôi răng siêu âm & Đánh bóng toàn hàm','COMPLETED','2026-11-08 16:14:45','Điều trị chẩn đoán: [K05.1] Viêm nướu mạn tính','2026-11-06'),(8,5,2,'[CĐ #1] Giai đoạn 2','PENDING',NULL,'Điều trị chẩn đoán: [K05.1] Viêm nướu mạn tính','2026-11-13'),(9,5,3,'[CĐ #1] Giai đoạn 3','PENDING',NULL,'Điều trị chẩn đoán: [K05.1] Viêm nướu mạn tính','2026-11-13'),(10,5,4,'[CĐ #1] Giai đoạn 4','PENDING',NULL,'Điều trị chẩn đoán: [K05.1] Viêm nướu mạn tính','2026-11-13'),(11,6,1,'[CĐ #1] Mở tủy, tạo hình ống tủy & Đặt thuốc sát khuẩn','COMPLETED','2026-11-06 18:58:58','Điều trị chẩn đoán: [K04.1] Hoại tử tủy răng','2026-11-06'),(12,6,2,'[CĐ #1] Hàn kín ống tủy vĩnh viễn & Trám phục hồi','COMPLETED','2026-11-08 16:31:08','Điều trị chẩn đoán: [K04.1] Hoại tử tủy răng','2026-11-10'),(13,7,1,'[CĐ #1] Mở tủy, tạo hình ống tủy & Đặt thuốc sát khuẩn','COMPLETED','2026-11-08 16:31:56','Điều trị chẩn đoán: [K04.1] Hoại tử tủy răng','2026-11-06'),(14,7,2,'[CĐ #1] Hàn kín ống tủy vĩnh viễn & Trám phục hồi','COMPLETED','2026-11-08 16:31:57','Điều trị chẩn đoán: [K04.1] Hoại tử tủy răng','2026-11-10'),(15,7,3,'[CĐ #2] Cạo vôi răng siêu âm & Đánh bóng toàn hàm','PENDING',NULL,'Điều trị chẩn đoán: [K05.1] Viêm nướu mạn tính','2026-11-06'),(16,8,1,'[CĐ #1] Chụp phim & Phẫu thuật nhổ răng khôn máy Piezotome','COMPLETED','2026-11-06 20:03:47','Điều trị chẩn đoán: [K01.1] Răng khôn mọc kẹt / mọc ngầm','2026-11-06'),(17,8,2,'[CĐ #1] Tái khám kiểm tra lành thương & Cắt chỉ','COMPLETED','2026-11-06 20:06:57','Điều trị chẩn đoán: [K01.1] Răng khôn mọc kẹt / mọc ngầm','2026-11-13'),(18,8,3,'[CĐ #1] Giai đoạn 3','COMPLETED','2026-11-06 20:06:58','Điều trị chẩn đoán: [K01.1] Răng khôn mọc kẹt / mọc ngầm','2026-11-13'),(19,9,1,'[CĐ #1] Chụp phim & Phẫu thuật nhổ răng khôn máy Piezotome','PENDING',NULL,'Điều trị chẩn đoán: [K01.1] Răng khôn mọc kẹt / mọc ngầm','2026-11-06'),(20,9,2,'[CĐ #1] Tái khám kiểm tra lành thương & Cắt chỉ','PENDING',NULL,'Điều trị chẩn đoán: [K01.1] Răng khôn mọc kẹt / mọc ngầm','2026-11-13'),(21,10,1,'[CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite','COMPLETED','2026-11-08 22:19:13','Điều trị chẩn đoán: [K02.1] Sâu ngà răng','2026-11-08'),(22,10,2,'[CĐ #1] Giai đoạn 2','PENDING',NULL,'Điều trị chẩn đoán: [K02.1] Sâu ngà răng','2026-11-15'),(23,10,3,'[CĐ #1] Giai đoạn 3','PENDING',NULL,'Điều trị chẩn đoán: [K02.1] Sâu ngà răng','2026-11-15'),(24,10,4,'[CĐ #1] Giai đoạn 4','PENDING',NULL,'Điều trị chẩn đoán: [K02.1] Sâu ngà răng','2026-11-15'),(25,11,1,'[SV #1] Sửa soạn xoang sâu & Trám phục hồi Composite','COMPLETED','2026-11-08 22:38:19','Dịch vụ: Xét nghiệm máu đông (PT/APTT/INR)','2026-11-08'),(26,11,2,'[SV #1] Giai đoạn 2','COMPLETED','2026-11-09 22:52:16','Dịch vụ: Xét nghiệm máu đông (PT/APTT/INR)','2026-11-11'),(27,11,3,'[SV #1] Giai đoạn 3','COMPLETED','2026-11-09 22:53:08','Dịch vụ: Xét nghiệm máu đông (PT/APTT/INR)','2026-11-14'),(28,11,4,'[SV #1] Giai đoạn 4','COMPLETED','2026-11-14 17:29:43','Dịch vụ: Xét nghiệm máu đông (PT/APTT/INR)','2026-11-17'),(29,11,5,'[SV #1] Giai đoạn 5','COMPLETED','2026-11-14 17:29:43','Dịch vụ: Xét nghiệm máu đông (PT/APTT/INR)','2026-11-20'),(30,11,6,'[SV #1] Giai đoạn 6','COMPLETED','2026-11-14 17:29:44','Dịch vụ: Xét nghiệm máu đông (PT/APTT/INR)','2026-11-23'),(31,12,1,'[CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite','PENDING',NULL,'Điều trị chẩn đoán: [K04.7] Áp xe quanh chóp răng không có lỗ rò','2026-11-08'),(32,12,2,'[CĐ #1] Giai đoạn 2','PENDING',NULL,'Điều trị chẩn đoán: [K04.7] Áp xe quanh chóp răng không có lỗ rò','2026-11-15'),(33,13,1,'[CĐ #1] Sửa soạn xoang sâu & Trám phục hồi Composite','COMPLETED','2026-11-09 22:25:09','Điều trị chẩn đoán: [K04.7] Áp xe quanh chóp răng không có lỗ rò','2026-11-09'),(34,13,2,'[CĐ #1] Giai đoạn 2','COMPLETED','2026-11-09 22:25:09','Điều trị chẩn đoán: [K04.7] Áp xe quanh chóp răng không có lỗ rò','2026-11-16'),(35,13,3,'[CĐ #1] Giai đoạn 3','PENDING',NULL,'Điều trị chẩn đoán: [K04.7] Áp xe quanh chóp răng không có lỗ rò','2026-11-16'),(36,14,1,'Giai đoạn 1: Tiểu phẫu & Điều trị cơ bản','IN_PROGRESS',NULL,'Xử lý răng khôn R48 và vệ sinh khoang miệng','2026-11-19'),(45,20,1,'[SV #1] Sửa soạn xoang sâu & Trám phục hồi Composite','COMPLETED','2026-11-15 14:23:12','Dịch vụ: chỉnh nha','2026-11-14'),(46,20,2,'[SV #1] Giai đoạn 2','COMPLETED','2026-11-18 21:28:40','Dịch vụ: chỉnh nha','2026-11-17'),(47,20,3,'[SV #1] Giai đoạn 3','PENDING',NULL,'Dịch vụ: chỉnh nha','2026-11-20'),(48,20,4,'[SV #1] Giai đoạn 4','PENDING',NULL,'Dịch vụ: chỉnh nha','2026-11-23'),(49,21,1,'[SV #1] Quy trình tiểu phẫu nhổ răng khôn mọc lệch','PENDING',NULL,'Dịch vụ: Tiểu phẫu nhổ răng khôn mọc lệch Piezotome','2026-11-16'),(50,22,1,'Quy trình Niềng răng Chỉnh nha mắc cài','PENDING',NULL,'Gồm 4 bước lâm sàng chuẩn BYT','2026-12-22'),(51,23,1,'[SV #1] Phục hình mão sứ Zirconia','IN_PROGRESS',NULL,'Dịch vụ: Bọc răng sứ Zirconia cao cấp','2026-11-22'),(52,24,1,'[SV #1] Phục hình mão sứ Zirconia','PENDING',NULL,'Dịch vụ: Bọc răng sứ Zirconia cao cấp','2026-11-22'),(53,25,1,'[SV #1] Phục hình mão sứ Zirconia','IN_PROGRESS',NULL,'Dịch vụ: Bọc răng sứ Zirconia cao cấp','2026-11-22'),(57,27,1,'[SV #1] Phục hình mão sứ Zirconia','IN_PROGRESS',NULL,'Dịch vụ: Bọc răng sứ Zirconia cao cấp','2026-11-22'),(58,27,2,'[SV #2] Lấy máu xét nghiệm','PENDING',NULL,'Dịch vụ: Lấy máu xét nghiệm tiền phẫu','2026-11-22'),(59,27,3,'[SV #3] niềng răng','PENDING',NULL,'Dịch vụ: chỉnh nha','2026-11-22'),(60,28,1,'[SV #1] Phục hình mão sứ Zirconia','IN_PROGRESS',NULL,'Dịch vụ: Bọc răng sứ Zirconia cao cấp','2026-11-22'),(61,28,2,'[SV #2] Lấy máu xét nghiệm','PENDING',NULL,'Dịch vụ: Lấy máu xét nghiệm tiền phẫu','2026-11-22'),(62,28,3,'[SV #3] niềng răng','PENDING',NULL,'Dịch vụ: chỉnh nha','2026-11-22'),(63,29,1,'[SV #1] 1','COMPLETED','2026-11-25 23:00:13','Dịch vụ: Nhổ răng vĩnh viễn','2026-11-25'),(64,29,2,'[SV #2] Lấy máu xét nghiệm','IN_PROGRESS',NULL,'Dịch vụ: Lấy máu xét nghiệm tiền phẫu','2026-11-25'),(65,29,3,'[SV #3] niềng răng','PENDING',NULL,'Dịch vụ: chỉnh nha','2026-11-25'),(66,30,1,'Giai đoạn 1: Khám & Điều trị hoàn tất','COMPLETED',NULL,'Phác đồ vệ sinh cao răng & Trám răng 46','2026-11-28'),(67,31,1,'Giai đoạn 1: Khám & Điều trị hoàn tất','COMPLETED',NULL,'Phác đồ điều trị tủy & Hàn phục hồi răng 25','2026-11-28'),(68,32,1,'Giai đoạn 1: Khám & Điều trị hoàn tất','COMPLETED',NULL,'Phác đồ trám phục hồi sâu men răng 16','2026-11-28'),(69,33,1,'Giai đoạn 1: Khám & Điều trị hoàn tất','COMPLETED',NULL,'Phác đồ điều trị viêm nướu & Lấy cao răng','2026-11-28'),(70,34,1,'Giai đoạn 1: Khám & Điều trị hoàn tất','COMPLETED',NULL,'Phác đồ điều trị nội nha & Trám phục hồi răng 36','2026-11-28'),(71,35,1,'[SV #1] Cạo vôi răng siêu âm & Đánh bóng toàn hàm','PENDING',NULL,'Dịch vụ: cạo vôi răng1','2026-11-28'),(72,35,2,'[SV #2] 1','IN_PROGRESS',NULL,'Dịch vụ: Nhổ răng vĩnh viễn','2026-11-28'),(73,36,1,'[SV #1] Điều trị tủy răng 01 chân','PENDING',NULL,'Dịch vụ: Điều trị tủy răng 01 chân','2026-11-28'),(74,37,1,'[SV #1] Nhổ răng','IN_PROGRESS',NULL,'Dịch vụ: nhổ răng khôn','2026-11-28'),(75,37,2,'[SV #2] Hàm giả tháo lắp toàn phần nhựa cứng','PENDING',NULL,'Dịch vụ: Hàm giả tháo lắp toàn phần nhựa cứng','2026-11-28'),(76,37,3,'[SV #3] Điều trị tủy răng 01 chân','PENDING',NULL,'Dịch vụ: Điều trị tủy răng 01 chân','2026-11-28'),(77,38,1,'[SV #1] nhổ răng khôn','IN_PROGRESS',NULL,'Dịch vụ: nhổ răng khôn','2026-11-28');
/*!40000 ALTER TABLE `treatment_plan_stages` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `treatment_plans`
--

DROP TABLE IF EXISTS `treatment_plans`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `treatment_plans` (
  `plan_id` bigint NOT NULL AUTO_INCREMENT,
  `plan_code` varchar(20) NOT NULL,
  `profile_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `doctor_id` bigint NOT NULL,
  `plan_name` varchar(200) NOT NULL,
  `total_estimated_cost` decimal(15,2) NOT NULL DEFAULT '0.00',
  `final_estimated_cost` decimal(15,2) NOT NULL DEFAULT '0.00',
  `status` enum('ACCEPTED','CANCELLED','COMPLETED','DRAFT','IN_PROGRESS','PROPOSED') NOT NULL,
  `start_date` date DEFAULT NULL,
  `expected_end_date` date DEFAULT NULL,
  `notes` text,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `sent_to_accounting` bit(1) DEFAULT NULL,
  `sent_to_accounting_at` datetime(6) DEFAULT NULL,
  `is_installment` bit(1) DEFAULT NULL,
  `total_paid_amount` decimal(15,2) NOT NULL,
  `visit_id` bigint DEFAULT NULL,
  PRIMARY KEY (`plan_id`),
  UNIQUE KEY `uk_plan_code` (`plan_code`),
  KEY `fk_tp_profile` (`profile_id`),
  KEY `fk_tp_branch` (`branch_id`),
  KEY `fk_tp_doctor` (`doctor_id`),
  KEY `FKljqd04rf4bhgawp2x1ys0gues` (`visit_id`),
  CONSTRAINT `fk_tp_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_tp_doctor` FOREIGN KEY (`doctor_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_tp_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE RESTRICT,
  CONSTRAINT `FKljqd04rf4bhgawp2x1ys0gues` FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`)
) ENGINE=InnoDB AUTO_INCREMENT=39 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `treatment_plans`
--

LOCK TABLES `treatment_plans` WRITE;
/*!40000 ALTER TABLE `treatment_plans` DISABLE KEYS */;
INSERT INTO `treatment_plans` VALUES (2,'KHDT32676519',15,1,1,'Kế hoạch điều trị: Nhổ răng khôn Piezotome (R-11,12,13,14,15,16,17,18,21,22,23,24,25,26,27,28)',160000.00,160000.00,'IN_PROGRESS','2026-11-02','2027-01-31','[Chẩn đoán: [K01.1] Răng khôn mọc kẹt / mọc ngầm (R-11, R-12, R-13, R-14, R-15, R-16, R-17, R-18, R-21, R-22, R-23, R-24, R-25, R-26, R-27, R-28)] | Lập phác đồ theo chẩn đoán chuyên môn','2026-11-02 22:17:57',_binary '','2026-11-08 16:30:33.517128',NULL,160000.00,NULL),(5,'KHDT65479252',15,1,8,'Kế hoạch điều trị: Cạo vôi răng siêu âm (R-11,12,13,14,15,16,17,18,21,22,23,24,25,26,27,28)',2550000.00,2550000.00,'COMPLETED','2026-11-06','2027-02-04','[Chẩn đoán: [K05.1] Viêm nướu mạn tính (R-11, R-12, R-13, R-14, R-15, R-16, R-17, R-18, R-21, R-22, R-23, R-24, R-25, R-26, R-27, R-28)] | Lập phác đồ theo chẩn đoán chuyên môn','2026-11-06 18:44:39',_binary '','2026-11-08 15:03:10.211107',NULL,2550000.00,NULL),(6,'KHDT66328306',15,1,8,'Kế hoạch điều trị: Điều trị tủy nội nha (R-11,12,13,14,15,16,17,18)',500000.00,500000.00,'COMPLETED','2026-11-06','2027-02-04','[Chẩn đoán: [K04.1] Hoại tử tủy răng (R-11, R-12, R-13, R-14, R-15, R-16, R-17, R-18)] | Lập phác đồ theo chẩn đoán chuyên môn','2026-11-06 18:58:48',NULL,NULL,NULL,500000.00,NULL),(7,'KHDT66946961',15,1,8,'Kế hoạch điều trị: Cạo vôi răng siêu âm (R-11,12,13,14,15,16,17,18,21,22,23,24,25,26,27,28)',160000.00,160000.00,'IN_PROGRESS','2026-11-06','2027-02-04','[Chẩn đoán: [K04.1] Hoại tử tủy răng (R-11, R-12, R-13, R-14, R-15, R-16, R-17, R-18) | [K05.1] Viêm nướu mạn tính (R-11, R-12, R-13, R-14, R-15, R-16, R-17, R-18, R-21, R-22, R-23, R-24, R-25, R-26, R-27, R-28)] | Lập phác đồ theo chẩn đoán chuyên môn','2026-11-06 19:09:07',_binary '','2026-11-08 16:32:02.228080',NULL,160000.00,NULL),(8,'KHDT70209375',2,1,8,'Kế hoạch điều trị: Nhổ răng khôn Piezotome (R-18)',500000.00,500000.00,'COMPLETED','2026-11-06','2027-02-04','[Chẩn đoán: [K01.1] Răng khôn mọc kẹt / mọc ngầm (R-18)] | Lập phác đồ theo chẩn đoán chuyên môn','2026-11-06 20:03:29',NULL,NULL,NULL,0.00,NULL),(9,'KHDT70403161',2,1,8,'Kế hoạch điều trị: Nhổ răng khôn Piezotome (R-18)',500000.00,500000.00,'ACCEPTED','2026-11-06','2027-02-04','[Chẩn đoán: [K01.1] Răng khôn mọc kẹt / mọc ngầm (R-18)] | Lập phác đồ theo chẩn đoán chuyên môn','2026-11-06 20:06:43',NULL,NULL,NULL,0.00,NULL),(10,'KHDT51006627',1,1,8,'Kế hoạch điều trị: Mẫu Trám răng sâu phục hồi Composite (R-14)',800000.00,800000.00,'IN_PROGRESS','2026-11-08','2027-01-01','[Chẩn đoán: [K02.1] Sâu ngà răng (R-14)] | Lập phác đồ theo chẩn đoán chuyên môn','2026-11-08 22:16:47',_binary '','2026-11-08 22:16:46.630069',NULL,0.00,NULL),(11,'KHDT52265896',14,1,8,'Kế hoạch điều trị: Mẫu Trám răng sâu phục hồi Composite (R-41,42,43,44,45,46,47,48)',1250000.00,1250000.00,'COMPLETED','2026-11-08','2027-02-06','Răng khôn mọc kẹt / mọc ngầm (R-41, R-42, R-43, R-44, R-45, R-46, R-47, R-48)] | Lập phác đồ theo chẩn đoán chuyên môn','2026-11-08 22:37:46',_binary '','2026-11-08 22:37:45.897562',_binary '',1250000.00,NULL),(12,'KHDT54213149',15,1,8,'Kế hoạch điều trị: Mẫu Trám răng sâu phục hồi Composite (R-17,18)',15000.00,15000.00,'ACCEPTED','2026-11-08','2027-02-06','[Chẩn đoán: [K04.7] Áp xe quanh chóp răng không có lỗ rò (R-17, R-18)] | Lập phác đồ theo chẩn đoán chuyên môn','2026-11-08 23:10:13',_binary '','2026-11-08 23:10:13.150352',NULL,15000.00,NULL),(13,'KHDT37902711',15,1,8,'Kế hoạch điều trị: Mẫu Trám răng sâu phục hồi Composite (R-17,18)',1190000.00,1190000.00,'IN_PROGRESS','2026-11-09','2026-11-16','[Chẩn đoán: [K04.7] Áp xe quanh chóp răng không có lỗ rò (R-17, R-18)] | Lập phác đồ theo chẩn đoán chuyên môn','2026-11-09 22:25:03',_binary '','2026-11-09 22:25:02.712322',NULL,1190000.00,NULL),(14,'KH-SEED-01',16,1,9,'Phác đồ nhổ răng khôn R48 & phục hình sứ Zirconia',7000000.00,7000000.00,'IN_PROGRESS','2026-11-12','2026-11-26','Điều trị 2 giai đoạn','2026-11-12 19:34:05',_binary '',NULL,NULL,0.00,NULL),(20,'KHDT60338425',19,1,8,'Kế hoạch điều trị: chỉnh nha',35000000.00,35000000.00,'IN_PROGRESS','2026-11-14','2026-11-21',NULL,'2026-11-14 19:45:38',_binary '','2026-11-14 19:45:38.434339',_binary '',0.00,NULL),(21,'KHDT35776269',14,1,8,'Kế hoạch điều trị: Tiểu phẫu nhổ răng khôn mọc lệch Piezotome (R-18)',2500000.00,2500000.00,'ACCEPTED','2026-11-16','2026-11-16','[Chẩn đoán: [K01.1] Răng khôn mọc kẹt / mọc ngầm (R-18)]','2026-11-16 20:29:36',_binary '','2026-11-16 20:29:36.271016',_binary '\0',0.00,NULL),(22,'KH-DEMO-1404',24,1,17,'Kế hoạch điều trị: Niềng răng Chỉnh nha mắc cài toàn hàm (4 bước)',32000000.00,32000000.00,'ACCEPTED','2026-11-22','2026-12-22','Mỗi bước trong giai đoạn đồng bộ 1-1 với Bàn quy trình bước & Thu ngân.','2026-11-22 08:17:41',_binary '\0',NULL,_binary '\0',0.00,NULL),(23,'KHDT14407307',20,1,16,'Kế hoạch điều trị: Bọc răng sứ Zirconia cao cấp',4500000.00,4500000.00,'IN_PROGRESS','2026-11-22','2026-11-22',NULL,'2026-11-22 09:26:47',_binary '','2026-11-22 09:26:47.307650',_binary '\0',0.00,NULL),(24,'KHDT16846971',20,1,16,'Kế hoạch điều trị: Bọc răng sứ Zirconia cao cấp',4500000.00,4500000.00,'ACCEPTED','2026-11-22','2026-11-22',NULL,'2026-11-22 10:07:27',_binary '','2026-11-22 10:07:26.972474',_binary '\0',0.00,NULL),(25,'KHDT20704365',23,1,17,'Kế hoạch điều trị: Bọc răng sứ Zirconia cao cấp',4500000.00,4500000.00,'IN_PROGRESS','2026-11-22','2026-11-22','[Chẩn đoán: [K01.1] Răng khôn hàm dưới phải R48 mọc lệch ngang 90° sát ống thần kinh (R-48)]','2026-11-22 11:11:44',_binary '','2026-11-22 11:11:44.366912',_binary '\0',0.00,NULL),(27,'KHDT30979946',16,1,16,'Kế hoạch điều trị: Bọc răng sứ Zirconia cao cấp & Lấy máu xét nghiệm tiền phẫu & chỉnh nha',29850000.00,29850000.00,'IN_PROGRESS','2026-11-22','2026-11-22',NULL,'2026-11-22 14:03:00',_binary '','2026-11-22 14:02:59.948171',_binary '\0',0.00,NULL),(28,'KHDT31883810',16,1,16,'Kế hoạch điều trị: Bọc răng sứ Zirconia cao cấp & Lấy máu xét nghiệm tiền phẫu & chỉnh nha',29850000.00,29850000.00,'IN_PROGRESS','2026-11-22','2026-11-22',NULL,'2026-11-22 14:18:04',_binary '','2026-11-22 14:18:03.812267',_binary '',0.00,NULL),(29,'KHDT21703128',4,1,8,'Kế hoạch điều trị: Nhổ răng vĩnh viễn & Lấy máu xét nghiệm tiền phẫu & chỉnh nha',25650000.00,25650000.00,'IN_PROGRESS','2026-11-25','2026-11-25',NULL,'2026-11-25 22:48:23',_binary '','2026-11-25 22:48:23.130868',_binary '\0',0.00,NULL),(30,'KHDT58237920',33,499,24,'Phác đồ vệ sinh cao răng & Trám răng 46',900000.00,900000.00,'COMPLETED','2026-11-28','2026-11-28','[Chẩn đoán: Sâu ngà răng hàm dưới phải (răng 46) kèm cao răng độ II] | Bệnh nhân hợp tác tốt, đã hoàn tất lấy cao răng và trám răng 46. Dặn tái khám sau 6 tháng.','2026-11-28 16:30:38',_binary '','2026-11-28 16:30:37.922434',_binary '\0',0.00,62),(31,'KHDT58238140',37,499,24,'Phác đồ điều trị tủy & Hàn phục hồi răng 25',650000.00,650000.00,'COMPLETED','2026-11-28','2026-11-28','[Chẩn đoán: Viêm tủy răng tiền hàm trên trái (răng 25)] | Điều trị tủy răng 25 hoàn tất, đã hàn phục hồi. Hẹn tái khám kiểm tra sau 2 tuần.','2026-11-28 16:30:38',_binary '','2026-11-28 16:30:38.147163',_binary '\0',0.00,63),(32,'KHDT58238838',34,499,25,'Phác đồ trám phục hồi sâu men răng 16',600000.00,600000.00,'COMPLETED','2026-11-28','2026-11-28','[Chẩn đoán: Sâu men răng mặt nhai răng 16] | Đã trám thẩm mỹ răng 16, khớp cắn ổn định, không cộm.','2026-11-28 16:30:39',_binary '','2026-11-28 16:30:38.839769',_binary '\0',0.00,64),(33,'KHDT58239462',35,499,26,'Phác đồ điều trị viêm nướu & Lấy cao răng',450000.00,450000.00,'COMPLETED','2026-11-28','2026-11-28','[Chẩn đoán: Viêm nướu mạn tính do mảng bám cao răng] | Đã vệ sinh cao răng toàn hàm, hướng dẫn vệ sinh răng miệng và dùng chỉ nha khoa.','2026-11-28 16:30:39',_binary '','2026-11-28 16:30:39.463316',_binary '\0',0.00,65),(34,'KHDT58240147',36,499,27,'Phác đồ điều trị nội nha & Trám phục hồi răng 36',2400000.00,2400000.00,'COMPLETED','2026-11-28','2026-11-28','[Chẩn đoán: Viêm tủy không hồi phục răng 36] | Hoàn tất điều trị nội nha răng 36 và trám phục hồi. Dặn theo dõi và hẹn kiểm tra sau 1 tuần.','2026-11-28 16:30:40',_binary '','2026-11-28 16:30:40.147417',_binary '\0',0.00,66),(35,'KHDT61629255',40,499,24,'Kế hoạch điều trị: cạo vôi răng1 & Nhổ răng vĩnh viễn',450000.00,450000.00,'IN_PROGRESS','2026-11-28','2026-11-28',NULL,'2026-11-28 17:27:09',_binary '','2026-11-28 17:27:09.256604',_binary '\0',0.00,69),(36,'KHDT62705438',2,1,8,'Kế hoạch ca khám hôm nay — Điều trị tủy răng 01 chân',400000.00,400000.00,'ACCEPTED','2026-11-28','2026-11-28',NULL,'2026-11-28 17:45:05',_binary '','2026-11-28 17:45:05.438379',_binary '\0',0.00,61),(37,'KHDT62906745',2,1,8,'Kế hoạch điều trị: nhổ răng khôn & Hàm giả tháo lắp toàn phần nhựa cứng',5700000.00,5700000.00,'IN_PROGRESS','2026-11-28','2026-11-28','[Chẩn đoán: [K01.1] Răng khôn mọc kẹt / mọc ngầm (R-18)]','2026-11-28 17:48:27',_binary '','2026-11-28 17:48:26.747829',_binary '\0',0.00,61),(38,'KHDT63609866',18,1,8,'Kế hoạch ca khám hôm nay — nhổ răng khôn',300000.00,300000.00,'IN_PROGRESS','2026-11-28','2026-11-28',NULL,'2026-11-28 18:00:10',_binary '','2026-11-28 18:00:09.866812',_binary '\0',0.00,70);
/*!40000 ALTER TABLE `treatment_plans` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `user_permissions`
--

DROP TABLE IF EXISTS `user_permissions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user_permissions` (
  `user_id` bigint NOT NULL,
  `permission_id` bigint NOT NULL,
  UNIQUE KEY `uk_user_permissions` (`user_id`,`permission_id`),
  KEY `FKq4qlrabt4s0etm9tfkoqfuib1` (`permission_id`),
  CONSTRAINT `FKkowxl8b2bngrxd1gafh13005u` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`),
  CONSTRAINT `FKq4qlrabt4s0etm9tfkoqfuib1` FOREIGN KEY (`permission_id`) REFERENCES `permissions` (`permission_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `user_permissions`
--

LOCK TABLES `user_permissions` WRITE;
/*!40000 ALTER TABLE `user_permissions` DISABLE KEYS */;
/*!40000 ALTER TABLE `user_permissions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `user_roles`
--

DROP TABLE IF EXISTS `user_roles`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user_roles` (
  `user_id` bigint NOT NULL,
  `role_id` bigint NOT NULL,
  PRIMARY KEY (`user_id`,`role_id`),
  UNIQUE KEY `uk_user_roles` (`user_id`,`role_id`),
  KEY `fk_ur_role` (`role_id`),
  CONSTRAINT `fk_ur_role` FOREIGN KEY (`role_id`) REFERENCES `roles` (`role_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_ur_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `user_roles`
--

LOCK TABLES `user_roles` WRITE;
/*!40000 ALTER TABLE `user_roles` DISABLE KEYS */;
INSERT INTO `user_roles` VALUES (1,1),(4,1),(7,2),(260,2),(261,2),(269,2),(270,2),(271,2),(281,2),(282,2),(283,2),(284,2),(161,3),(262,3),(285,3),(6,4),(263,4),(286,4),(5,5),(8,5),(203,5),(265,5),(266,5),(267,5),(268,5),(273,5),(274,5),(275,5),(276,5),(287,5),(288,5),(289,5);
/*!40000 ALTER TABLE `user_roles` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `users`
--

DROP TABLE IF EXISTS `users`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `users` (
  `user_id` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(50) NOT NULL,
  `password` varchar(255) NOT NULL COMMENT 'BCrypt hash password',
  `email` varchar(100) NOT NULL,
  `phone_number` varchar(20) NOT NULL,
  `branch_id` bigint DEFAULT NULL COMMENT 'Chi nhánh trực thuộc chính (User.java)',
  `user_type` enum('STAFF','PATIENT') NOT NULL DEFAULT 'PATIENT',
  `status` varchar(50) DEFAULT 'ACTIVE',
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `created_date` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `last_login_at` datetime DEFAULT NULL,
  `custom_permissions_enabled` bit(1) DEFAULT NULL,
  PRIMARY KEY (`user_id`),
  UNIQUE KEY `uk_users_username` (`username`),
  UNIQUE KEY `uk_users_email` (`email`),
  UNIQUE KEY `uk_users_phone_number` (`phone_number`),
  KEY `fk_users_branch` (`branch_id`),
  CONSTRAINT `fk_users_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=290 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Tài khoản người dùng';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `users`
--

LOCK TABLES `users` WRITE;
/*!40000 ALTER TABLE `users` DISABLE KEYS */;
INSERT INTO `users` VALUES (1,'admin','$2a$10$5s12DPJUuk1DmfTPTZeAUOogKkXPlkSgVQ1TvTEI2NtnDOAlL4MBe','admin@dentalclinic.com','0988888888',NULL,'STAFF','ACTIVE',1,'2026-10-19 17:50:45','2026-11-28 18:18:49','2026-11-28 18:18:49',_binary '\0'),(4,'admin1','$2a$12$e1afgIGRwcQ5ni8hSDPhPu2HzjEwD9AA46yexHqWMRYiLqfbEkKhO','admin1@gmail.com','0900000000',NULL,'STAFF','ACTIVE',1,'2026-10-19 17:58:54','2026-11-29 21:32:26','2026-11-29 21:32:26',_binary '\0'),(5,'patient1','$2a$12$zBvnB9thDspZZ.4Y/aisceCjGUjDoW1ggKT.R9FcADLEow7SKKxeG','patient1@gmail.com','0111111111',1,'PATIENT','ACTIVE',1,'2026-10-21 16:00:30','2026-11-28 22:12:04','2026-11-28 22:12:04',_binary '\0'),(6,'ketoan','$2a$12$oZgui.FUG1dxSjYQeAlIeOVy31jG1YGzDxtXEHQObKuzUgDNJWUCu','ketoan@gmail.com','0222222222',1,'STAFF','ACTIVE',1,'2026-10-24 14:48:38','2026-11-28 17:27:56','2026-11-28 17:27:56',_binary '\0'),(7,'doctor','$2a$12$XQR83Ak0tswqk1.9n9WQJukC570HQ25QlEfxPEZzDj4CMA.xKphlS','doctorhuytest1@gmail.com','0333333333',1,'STAFF','ACTIVE',1,'2026-10-24 21:29:17','2026-11-15 14:12:37','2026-11-15 14:12:37',_binary '\0'),(8,'patient2','$2a$12$c6V1UY26AueTisxrH1/tuOMPPqS3fiEMuN69S0fHSOXQGEjuE2Jea','patient2@gmail.com','0444444444',1,'PATIENT','ACTIVE',1,'2026-10-26 14:43:52','2026-11-11 16:21:25','2026-11-11 16:21:25',_binary '\0'),(161,'reception_ft07','$2a$12$RbWVP4hJxl2SqMK/KBHQkuM0YXlKtyg9383z8yqezCdJvJdzsGmy6','reception.ft07@dentalclinic.test','0907700007',1,'STAFF','ACTIVE',1,'2026-10-28 19:50:39','2026-11-28 16:07:57','2026-11-28 16:07:57',_binary '\0'),(203,'hoanghuy','$2a$10$UbcNteRr6sxZO/WC4O9.x.nwvmqoQRgC6VmcEJ0XXoH2EDtEbsyWW','hoanghuy162k3@gmail.com','0394151684',1,'PATIENT','ACTIVE',1,'2026-10-29 09:37:23','2026-11-28 17:32:38','2026-11-28 17:32:38',_binary '\0'),(260,'bs_hoang','$2a$10$5s12DPJUuk1DmfTPTZeAUOogKkXPlkSgVQ1TvTEI2NtnDOAlL4MBe','bs.hoang@dentalclinic.com','0901000101',1,'STAFF','ACTIVE',1,'2026-11-12 19:34:05','2026-11-12 19:34:05',NULL,_binary '\0'),(261,'bs_huong','$2a$10$5s12DPJUuk1DmfTPTZeAUOogKkXPlkSgVQ1TvTEI2NtnDOAlL4MBe','bs.huong@dentalclinic.com','0901000102',2,'STAFF','ACTIVE',1,'2026-11-12 19:34:05','2026-11-12 19:34:05',NULL,_binary '\0'),(262,'letan_01','$2a$10$5s12DPJUuk1DmfTPTZeAUOogKkXPlkSgVQ1TvTEI2NtnDOAlL4MBe','letan01@dentalclinic.com','0901000201',1,'STAFF','ACTIVE',1,'2026-11-12 19:34:05','2026-11-12 19:34:05',NULL,_binary '\0'),(263,'ketoan_01','$2a$10$5s12DPJUuk1DmfTPTZeAUOogKkXPlkSgVQ1TvTEI2NtnDOAlL4MBe','ketoan01@dentalclinic.com','0901000301',1,'STAFF','ACTIVE',1,'2026-11-12 19:34:05','2026-11-12 19:34:05',NULL,_binary '\0'),(264,'kho_01','$2a$10$5s12DPJUuk1DmfTPTZeAUOogKkXPlkSgVQ1TvTEI2NtnDOAlL4MBe','kho01@dentalclinic.com','0901000401',2,'STAFF','ACTIVE',1,'2026-11-12 19:34:05','2026-11-12 19:34:05',NULL,_binary '\0'),(265,'bn_bao','$2a$10$5s12DPJUuk1DmfTPTZeAUOogKkXPlkSgVQ1TvTEI2NtnDOAlL4MBe','bao.pham@gmail.com','0918000101',1,'PATIENT','ACTIVE',1,'2026-11-12 19:34:05','2026-11-12 19:34:05',NULL,_binary '\0'),(266,'bn_thao','$2a$10$5s12DPJUuk1DmfTPTZeAUOogKkXPlkSgVQ1TvTEI2NtnDOAlL4MBe','thao.le@gmail.com','0918000102',2,'PATIENT','ACTIVE',1,'2026-11-12 19:34:05','2026-11-12 19:34:05',NULL,_binary '\0'),(267,'bn_minh','$2a$10$5s12DPJUuk1DmfTPTZeAUOogKkXPlkSgVQ1TvTEI2NtnDOAlL4MBe','minh.tran@gmail.com','0918000103',2,'PATIENT','ACTIVE',1,'2026-11-12 19:34:05','2026-11-12 19:34:05',NULL,_binary '\0'),(268,'hanhpham','$2a$2a$2a$12$PJFu/5f2/Bbk1nDGwUkDeOvp5IDhio29ANO/wnkbkvx0HJmivYs..','hoanghuy16112k3@gmail.com','0888888888',1,'PATIENT','ACTIVE',1,'2026-11-14 11:32:37','2026-11-25 23:17:49','2026-11-14 11:32:37',_binary '\0'),(269,'huy_bacsi2','$2a$10$OQn6C6.RLLZc9b1jswZPE.TUjeC9kYeYdU6TLoXm/or1zrTll.UKG','doctor2@gmail.com','09777777777',1,'STAFF','ACTIVE',1,'2026-11-20 09:13:48','2026-11-22 13:22:58','2026-11-22 13:22:58',_binary '\0'),(270,'bs_khoa','$2a$10$5s12DPJUuk1DmfTPTZeAUOTBXAxRXBHOzcYWLapGXz3mqXFImJlIe','bs.khoa.demo@dentalclinic.com','0904221001',1,'STAFF','ACTIVE',1,'2026-11-22 08:14:24','2026-11-22 08:14:24',NULL,_binary '\0'),(271,'bs_anh','$2a$10$5s12DPJUuk1DmfTPTZeAUOTBXAxRXBHOzcYWLapGXz3mqXFImJlIe','bs.anh.demo@dentalclinic.com','0904221002',1,'STAFF','ACTIVE',1,'2026-11-22 08:14:24','2026-11-22 08:14:24',NULL,_binary '\0'),(273,'bn_tuan16','$2a$10$5s12DPJUuk1DmfTPTZeAUOTBXAxRXBHOzcYWLapGXz3mqXFImJlIe','tuan.nguyen16@gmail.com','0904221816',1,'PATIENT','ACTIVE',1,'2026-11-22 08:16:14','2026-11-22 08:16:14',NULL,_binary '\0'),(274,'bn_ha36','$2a$10$5s12DPJUuk1DmfTPTZeAUOTBXAxRXBHOzcYWLapGXz3mqXFImJlIe','ha.tran36@gmail.com','0912785036',1,'PATIENT','ACTIVE',1,'2026-11-22 08:16:14','2026-11-22 08:16:14',NULL,_binary '\0'),(275,'bn_nam48','$2a$10$5s12DPJUuk1DmfTPTZeAUOTBXAxRXBHOzcYWLapGXz3mqXFImJlIe','nam.le48@gmail.com','0988334048',1,'PATIENT','ACTIVE',1,'2026-11-22 08:16:14','2026-11-22 08:16:14',NULL,_binary '\0'),(276,'bn_vy14','$2a$10$5s12DPJUuk1DmfTPTZeAUOTBXAxRXBHOzcYWLapGXz3mqXFImJlIe','vy.pham14@gmail.com','0905141414',1,'PATIENT','ACTIVE',1,'2026-11-22 08:16:14','2026-11-22 08:16:14',NULL,_binary '\0'),(281,'bs_cn04_01','$2a$10$Zfv5ipq/Shz4WbwDoVbZ4OcyaEC.zqujJ3RlOhQFhGeuDPMbfNdS.','bs.khang.cn04@dentalclinic.com','0904000101',499,'STAFF','ACTIVE',1,'2026-11-28 16:25:33','2026-11-28 17:25:04','2026-11-28 17:25:04',_binary '\0'),(282,'bs_cn04_02','$2a$10$aVu7474vbCJU22doI/fSKu4XUSIRMD04gO/8ii8GRzBY.MnfZaFU2','bs.vy.cn04@dentalclinic.com','0904000102',499,'STAFF','ACTIVE',1,'2026-11-28 16:25:33','2026-11-28 16:31:01','2026-11-28 16:31:01',_binary '\0'),(283,'bs_cn04_03','$2a$10$IRXv00xW7mZdsEMY2h7XQuqKIwAgd8JPUXzkggee0QZ0ZbyY0o1D6','bs.dung.cn04@dentalclinic.com','0904000103',499,'STAFF','ACTIVE',1,'2026-11-28 16:25:33','2026-11-28 16:30:39','2026-11-28 16:30:39',_binary '\0'),(284,'bs_cn04_04','$2a$10$hzEra18O1B18xErk4U7CkuEEtSDinK/QM56fnc5oidFo0252px/wa','bs.linh.cn04@dentalclinic.com','0904000104',499,'STAFF','ACTIVE',1,'2026-11-28 16:25:34','2026-11-28 16:30:40','2026-11-28 16:30:40',_binary '\0'),(285,'letan_cn04','$2a$10$w30N9i1dDyCiSuW8hFyFVOquZNOU9xc65FAjmmMFxpRj3cRwC4NqC','letan.cn04@dentalclinic.com','0904000201',499,'STAFF','ACTIVE',1,'2026-11-28 16:25:34','2026-11-28 17:22:34','2026-11-28 17:22:34',_binary '\0'),(286,'ketoan_cn04','$2a$10$uGenT6PGN1fNEkOZSb3jvOY2vSVSkp.WqK7T.YbPEHkW7HiRsvmy.','ketoan.cn04@dentalclinic.com','0904000301',499,'STAFF','ACTIVE',1,'2026-11-28 16:25:35','2026-11-28 16:35:08','2026-11-28 16:35:08',_binary '\0'),(287,'bn_minh_cn04','$2a$10$knXaLDM7bmRD49UDp5CA5.QmznFtva9PgnGc8tLBKphz/cv/YPLZS','minh.nguyen.cn04@gmail.com','0904550001',NULL,'PATIENT','ACTIVE',1,'2026-11-28 16:32:44','2026-11-28 16:36:19','2026-11-28 16:36:19',_binary '\0'),(288,'bn_huy_cn04','$2a$10$m11jbH.FyjyGJg6umrRLBeSpVpurviB866rgGA4Mf6aTu3PZp9vHC','huy.hoang.cn04@gmail.com','0904550006',NULL,'PATIENT','ACTIVE',1,'2026-11-28 16:38:34','2026-11-28 16:38:54','2026-11-28 16:38:54',_binary '\0'),(289,'mỹ lệ','$2a$12$yErlJrNCRj.tmvqUtLcBbOkedwhOBnvernp5WWqnPtzkeKyBAgQju','myle123@gmail.com','033234112',499,'PATIENT','ACTIVE',1,'2026-11-28 16:38:34','2026-11-28 21:45:48','2026-11-28 21:45:48',_binary '\0');
/*!40000 ALTER TABLE `users` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Temporary view structure for view `v_branch_low_stock_alerts`
--

DROP TABLE IF EXISTS `v_branch_low_stock_alerts`;
/*!50001 DROP VIEW IF EXISTS `v_branch_low_stock_alerts`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `v_branch_low_stock_alerts` AS SELECT 
 1 AS `branch_id`,
 1 AS `branch_name`,
 1 AS `material_id`,
 1 AS `material_code`,
 1 AS `material_name`,
 1 AS `unit`,
 1 AS `current_stock`,
 1 AS `min_stock_threshold`,
 1 AS `shortage_quantity`*/;
SET character_set_client = @saved_cs_client;

--
-- Temporary view structure for view `v_patient_debt_summary`
--

DROP TABLE IF EXISTS `v_patient_debt_summary`;
/*!50001 DROP VIEW IF EXISTS `v_patient_debt_summary`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `v_patient_debt_summary` AS SELECT 
 1 AS `profile_id`,
 1 AS `patient_code`,
 1 AS `full_name`,
 1 AS `phone_number`,
 1 AS `preferred_branch_id`,
 1 AS `total_unpaid_invoices`,
 1 AS `total_billed_amount`,
 1 AS `total_paid_amount`,
 1 AS `total_outstanding_debt`,
 1 AS `latest_invoice_date`*/;
SET character_set_client = @saved_cs_client;

--
-- Table structure for table `visits`
--

DROP TABLE IF EXISTS `visits`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `visits` (
  `visit_id` bigint NOT NULL AUTO_INCREMENT,
  `visit_code` varchar(20) NOT NULL,
  `profile_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `appointment_id` bigint DEFAULT NULL,
  `visit_type` enum('APPOINTMENT','EMERGENCY','WALK_IN') NOT NULL,
  `check_in_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `initial_symptoms` varchar(500) DEFAULT NULL,
  `primary_doctor_id` bigint DEFAULT NULL,
  `room_id` bigint DEFAULT NULL,
  `chair_id` bigint DEFAULT NULL,
  `status` enum('CANCELLED','COMPLETED','IN_EXAM','IN_TREATMENT','WAITING','WAITING_PARACLINICAL','WAITING_PAYMENT','WAITING_RESULT') NOT NULL,
  `completed_at` datetime DEFAULT NULL,
  `notes` text,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `actual_end_time` datetime(6) DEFAULT NULL,
  `actual_start_time` datetime(6) DEFAULT NULL,
  `is_booked_and_on_time` bit(1) NOT NULL,
  `is_emergency` bit(1) NOT NULL,
  PRIMARY KEY (`visit_id`),
  UNIQUE KEY `uk_visit_code` (`visit_code`),
  UNIQUE KEY `uk_ft07_visit_appointment` (`appointment_id`),
  KEY `idx_visit_branch_date` (`branch_id`,`check_in_at`),
  KEY `fk_visit_room` (`room_id`),
  KEY `fk_visit_chair` (`chair_id`),
  KEY `idx_ft07_profile_status` (`profile_id`,`status`),
  KEY `idx_visit_doctor_queue` (`primary_doctor_id`,`status`,`check_in_at`),
  KEY `idx_visit_appointment` (`appointment_id`),
  CONSTRAINT `fk_ft07_visit_appointment` FOREIGN KEY (`appointment_id`) REFERENCES `appointments` (`appointment_id`),
  CONSTRAINT `fk_visit_appt` FOREIGN KEY (`appointment_id`) REFERENCES `appointments` (`appointment_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_visit_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_visit_chair` FOREIGN KEY (`chair_id`) REFERENCES `dental_chairs` (`chair_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_visit_doctor` FOREIGN KEY (`primary_doctor_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_visit_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_visit_room` FOREIGN KEY (`room_id`) REFERENCES `rooms` (`room_id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=72 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Lượt khám bệnh nhân';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `visits`
--

LOCK TABLES `visits` WRITE;
/*!40000 ALTER TABLE `visits` DISABLE KEYS */;
INSERT INTO `visits` VALUES (1,'VIS-MAU-01',1,1,NULL,'APPOINTMENT','2026-10-22 10:23:53','Triệu chứng mẫu 1: Đau nhức răng',1,NULL,NULL,'WAITING_PAYMENT',NULL,'[Tự động kết chuyển chờ thanh toán do quá hạn ngày khám (2026-10-22)]','2026-10-22 10:23:53','2026-11-26 09:31:29.951184',NULL,_binary '\0',_binary '\0'),(7,'VIS-FT21-DEMO-02',1,1,NULL,'WALK_IN','2026-10-24 20:41:35',NULL,1,NULL,NULL,'WAITING_PAYMENT',NULL,NULL,'2026-10-24 20:41:35',NULL,NULL,_binary '\0',_binary '\0'),(9,'VIS-FT21-DEMO-03',2,1,NULL,'WALK_IN','2026-10-26 15:40:28',NULL,1,NULL,NULL,'COMPLETED','2026-11-05 21:54:05',NULL,'2026-10-26 15:40:28',NULL,NULL,_binary '\0',_binary '\0'),(11,'VISFT0708',10,1,NULL,'WALK_IN','2026-10-28 19:50:39','Đang chờ khám từ trước',NULL,NULL,NULL,'CANCELLED',NULL,'[Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-10-28]','2026-10-28 19:50:39','2026-11-26 09:31:29.951184',NULL,_binary '\0',_binary '\0'),(12,'VISFT0710',12,1,8,'APPOINTMENT','2026-10-28 19:50:39','Khám tổng quát',NULL,NULL,NULL,'CANCELLED',NULL,'[Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-10-28]','2026-10-28 19:50:39','2026-11-26 09:31:29.951184',NULL,_binary '\0',_binary '\0'),(13,'VT8-FD550812',2,1,NULL,'WALK_IN','2026-10-28 22:41:06',NULL,1,NULL,NULL,'WAITING_PAYMENT',NULL,'DEMO V8: du lieu mo phong ban giao bac si','2026-10-28 22:41:06',NULL,NULL,_binary '\0',_binary '\0'),(15,'VIS10007',15,1,NULL,'WALK_IN','2026-11-02 19:51:41','Khám và điều trị tại ghế theo yêu cầu',1,NULL,NULL,'COMPLETED','2026-11-05 20:52:31',NULL,'2026-11-02 19:51:41',NULL,NULL,_binary '\0',_binary '\0'),(16,'V45FD012E3DDA4B81',15,1,18,'APPOINTMENT','2026-11-06 18:41:12','Dữ liệu test: khám răng để kiểm tra luồng lập hóa đơn, Đau nhức khi ăn nhai, Chảy máu chân răng, Khám định kỳ & Lấy cao răng, Tư vấn cấy ghép Implant, Ê buốt nóng lạnh',8,NULL,NULL,'COMPLETED','2026-11-08 16:29:22',NULL,'2026-11-06 18:41:12',NULL,NULL,_binary '\0',_binary '\0'),(17,'VCB2FA649C2EA4CE2',2,1,19,'APPOINTMENT','2026-11-06 19:56:00','test2',8,NULL,NULL,'COMPLETED','2026-11-08 16:33:02',NULL,'2026-11-06 19:56:00',NULL,NULL,_binary '\0',_binary '\0'),(18,'V7DC8448F31804093',15,1,20,'APPOINTMENT','2026-11-08 15:02:12','không',8,NULL,NULL,'WAITING_PAYMENT',NULL,NULL,'2026-11-08 15:02:12',NULL,NULL,_binary '\0',_binary '\0'),(19,'VD58FE3BA98314DCC',1,1,23,'APPOINTMENT','2026-11-08 20:43:18','Dữ liệu test: khám răng để kiểm tra luồng lập hóa đơn',8,NULL,NULL,'COMPLETED','2026-11-08 22:25:44',NULL,'2026-11-08 20:43:18',NULL,NULL,_binary '\0',_binary '\0'),(20,'VB0E47B51032446BE',2,1,21,'APPOINTMENT','2026-11-08 22:07:40','1, Đau nhức khi ăn nhai, Ê buốt nóng lạnh',8,NULL,NULL,'WAITING_PAYMENT',NULL,'[Tự động kết chuyển chờ thanh toán do quá hạn ngày khám (2026-11-08)]','2026-11-08 22:07:40','2026-11-26 09:31:29.951184',NULL,_binary '\0',_binary '\0'),(21,'V890BCB349F324BC4',14,1,25,'APPOINTMENT','2026-11-08 22:32:51','1',8,NULL,NULL,'COMPLETED','2026-11-08 22:39:52',NULL,'2026-11-08 22:32:51',NULL,NULL,_binary '\0',_binary '\0'),(22,'V8A3F25AAE8FB4CB0',14,1,26,'APPOINTMENT','2026-11-09 14:46:27','lươt 2',8,NULL,NULL,'COMPLETED','2026-11-09 22:55:43',NULL,'2026-11-09 14:46:27',NULL,NULL,_binary '\0',_binary '\0'),(23,'VIS-SEED-01',16,1,27,'APPOINTMENT','2026-11-12 18:04:05','Đau nhức răng khôn R48 mọc lệch',9,2,2,'COMPLETED','2026-11-12 19:04:05','Đã tiểu phẫu nhổ R48 an toàn','2026-11-12 19:34:05',NULL,NULL,_binary '\0',_binary '\0'),(24,'VIS-SEED-02',17,2,28,'APPOINTMENT','2026-11-12 18:54:05','Ê buốt răng hàm R36 khi uống lạnh',10,6,5,'CANCELLED',NULL,'Đang khám và điều trị nội nha R36 | [Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-11-12]','2026-11-12 19:34:05','2026-11-26 09:31:29.951184',NULL,_binary '\0',_binary '\0'),(25,'VIS-SEED-03',18,2,NULL,'WALK_IN','2026-11-12 19:14:05','Lấy cao răng & đánh bóng định kỳ',10,5,4,'CANCELLED',NULL,'Đã cấp số ưu tiên chờ gọi vào phòng | Tự động đóng lượt khám chưa hoàn tất từ ngày trước (2026-11-12)','2026-11-12 19:34:05',NULL,NULL,_binary '\0',_binary '\0'),(26,'VIS-SEED-04',16,1,NULL,'WALK_IN','2026-11-12 19:19:05','Kiểm tra phim X-quang răng hàm dưới',9,1,1,'CANCELLED',NULL,'Đang chờ kết quả X-quang | [Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-11-12]','2026-11-12 19:34:05','2026-11-26 09:31:29.951184',NULL,_binary '\0',_binary '\0'),(30,'V3776C40785EF4B55',14,498,34,'APPOINTMENT','2026-11-13 19:52:51','123',8,7,6,'CANCELLED',NULL,'Tự động đóng lượt khám chưa hoàn tất từ ngày trước (2026-11-13)','2026-11-13 19:52:51',NULL,NULL,_binary '\0',_binary '\0'),(31,'V7D143F9726F5470B',16,1,30,'APPOINTMENT','2026-11-13 19:59:16','Tái khám cắt chỉ sau nhổ răng',9,1,1,'CANCELLED',NULL,'[Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-11-13]','2026-11-13 19:59:16','2026-11-26 09:31:29.951184',NULL,_binary '\0',_binary '\0'),(32,'V3190B914DF574CC1',2,498,36,'EMERGENCY','2026-11-13 20:11:34','123',8,7,6,'CANCELLED',NULL,'Tự động đóng lượt khám chưa hoàn tất từ ngày trước (2026-11-13)','2026-11-13 20:11:34',NULL,NULL,_binary '\0',_binary '\0'),(33,'V8A0FD82943FB4C10',15,498,37,'APPOINTMENT','2026-11-13 20:30:38','123',8,7,6,'CANCELLED',NULL,'[Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-11-13]','2026-11-13 20:30:38','2026-11-26 09:31:29.951184',NULL,_binary '\0',_binary '\0'),(34,'VD309716BE36045FE',19,1,42,'APPOINTMENT','2026-11-14 11:33:54','chỉnh nha',8,NULL,NULL,'WAITING_PAYMENT',NULL,'[Tự động kết chuyển chờ thanh toán do quá hạn ngày khám (2026-11-14)]','2026-11-14 11:33:54','2026-11-26 09:31:29.951184',NULL,_binary '\0',_binary '\0'),(35,'V1291D124BA4A4A43',2,498,43,'APPOINTMENT','2026-11-14 16:39:47','j',8,7,6,'CANCELLED',NULL,'Tự động đóng lượt khám chưa hoàn tất từ ngày trước (2026-11-14)','2026-11-14 16:39:47',NULL,NULL,_binary '\0',_binary '\0'),(36,'V736296F7AAE940AB',14,1,44,'APPOINTMENT','2026-11-14 16:41:10','q',8,NULL,NULL,'COMPLETED','2026-11-16 20:29:41',NULL,'2026-11-14 16:41:10',NULL,NULL,_binary '\0',_binary '\0'),(37,'VE9547DD6517C4B40',18,498,45,'APPOINTMENT','2026-11-20 09:19:49','1',8,7,6,'CANCELLED',NULL,'Tự động đóng lượt khám chưa hoàn tất từ ngày trước (2026-11-20)','2026-11-20 09:19:49',NULL,NULL,_binary '',_binary '\0'),(38,'V29CC35E281324E19',17,498,46,'APPOINTMENT','2026-11-20 09:20:07','2',8,7,6,'CANCELLED',NULL,'[Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-11-20]','2026-11-20 09:20:07','2026-11-26 09:31:29.951184',NULL,_binary '',_binary '\0'),(39,'V69D175FA889E412E',5,1,47,'APPOINTMENT','2026-11-20 12:34:42','3',16,3,3,'COMPLETED','2026-11-20 12:38:47',NULL,'2026-11-20 12:34:42','2026-11-20 12:38:46.705895','2026-11-20 12:35:42.831330',_binary '\0',_binary '\0'),(40,'VE85F53E175FE4AF3',9,1,48,'APPOINTMENT','2026-11-20 12:36:41','4',16,3,3,'COMPLETED','2026-11-20 14:04:18',NULL,'2026-11-20 12:36:41','2026-11-20 14:04:17.579235','2026-11-20 12:38:54.501348',_binary '\0',_binary '\0'),(41,'VCDBA619646F544B1',6,1,50,'APPOINTMENT','2026-11-20 13:59:35','h',8,NULL,NULL,'CANCELLED',NULL,'Tự động đóng lượt khám chưa hoàn tất từ ngày trước (2026-11-20)','2026-11-20 13:59:35',NULL,NULL,_binary '\0',_binary '\0'),(42,'V83EFAC96E8C4483A',1,1,54,'APPOINTMENT','2026-11-20 14:00:14','5',8,NULL,NULL,'CANCELLED',NULL,'[Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-11-20]','2026-11-20 14:00:14','2026-11-26 09:31:29.951184',NULL,_binary '\0',_binary '\0'),(43,'VC117BF830ADF4A6B',4,1,55,'APPOINTMENT','2026-11-20 14:04:47','3',16,3,3,'CANCELLED',NULL,'[Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-11-20]','2026-11-20 14:04:47','2026-11-26 09:31:29.951184','2026-11-20 14:06:32.226299',_binary '\0',_binary '\0'),(44,'VB7663E369CB14BFA',2,1,56,'APPOINTMENT','2026-11-20 14:05:02','6',16,NULL,NULL,'CANCELLED',NULL,'Tự động đóng lượt khám chưa hoàn tất từ ngày trước (2026-11-20)','2026-11-20 14:05:02',NULL,NULL,_binary '\0',_binary '\0'),(45,'VE7DD0AF2ED6343CD',19,1,57,'APPOINTMENT','2026-11-20 14:07:44','u',8,NULL,NULL,'CANCELLED',NULL,'[Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-11-20]','2026-11-20 14:07:44','2026-11-26 09:31:29.951184',NULL,_binary '\0',_binary '\0'),(46,'VB1B0CE539A59426A',18,1,59,'APPOINTMENT','2026-11-21 15:15:14','3',8,3,3,'CANCELLED',NULL,'[Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-11-21]','2026-11-21 15:15:14','2026-11-26 09:31:29.951184','2026-11-21 18:08:26.562487',_binary '\0',_binary '\0'),(47,'V23203A2050E74C42',20,1,58,'EMERGENCY','2026-11-21 15:15:18','2',16,1,1,'WAITING_PAYMENT',NULL,NULL,'2026-11-21 15:15:18','2026-11-22 10:09:52.391654','2026-11-21 15:29:45.871681',_binary '\0',_binary ''),(48,'V700E417C48414B8C',2,1,60,'APPOINTMENT','2026-11-21 15:21:15','5',8,NULL,NULL,'CANCELLED',NULL,'[Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-11-21]','2026-11-21 15:21:15','2026-11-26 09:31:29.951184',NULL,_binary '\0',_binary '\0'),(49,'V7E76387E45694F91',20,1,61,'APPOINTMENT','2026-11-22 08:11:23','1',16,1,1,'WAITING_PAYMENT',NULL,NULL,'2026-11-22 08:11:23','2026-11-22 10:10:50.908133','2026-11-22 08:11:36.368426',_binary '\0',_binary '\0'),(50,'VIS-DEMO-1601',21,1,NULL,'APPOINTMENT','2026-11-22 06:46:14','Ca R16 · Phục hình mão toàn sứ Zirconia sau nội nha (Labo LAB-2026-016 - Buổi Thử mão)',17,2,2,'WAITING_PAYMENT',NULL,'Demo Bước 3 Thử mão · Khung Phục hình/Labo + Trường Độ khít + Lưu 2 buổi','2026-11-22 08:16:14','2026-11-22 11:21:27.661968','2026-11-22 06:46:14.000000',_binary '',_binary '\0'),(51,'VIS-DEMO-3602',22,1,NULL,'APPOINTMENT','2026-11-22 07:11:14','Ca R36 · Combo Điều trị tủy & Bọc mão sứ Zirconia (Đang thực hiện nội nha)',18,2,2,'WAITING_PAYMENT',NULL,'Demo Combo 2 dịch vụ nối tiếp: Điều trị tủy -> Phục hình mão sứ + Labo LAB-2026-036','2026-11-22 08:16:14','2026-11-22 11:21:37.136537','2026-11-22 07:11:14.000000',_binary '',_binary '\0'),(52,'VIS-DEMO-4803',23,1,NULL,'APPOINTMENT','2026-11-22 07:36:14','Ca R48 · Tiểu phẫu nhổ răng khôn hàm dưới mọc lệch 90 độ sát ống thần kinh',17,2,2,'WAITING_PAYMENT',NULL,'Demo thêm bước phát sinh (Adhoc Step) trong ca nhổ răng khôn','2026-11-22 08:16:14','2026-11-22 11:21:14.862294','2026-11-22 07:36:14.000000',_binary '',_binary '\0'),(53,'VIS-DEMO-1404',24,1,NULL,'APPOINTMENT','2026-11-22 08:01:14','Ca Niềng răng chỉnh nha toàn hàm · Có sẵn Kế hoạch điều trị 4 bước (32.000.000 đ)',17,3,3,'CANCELLED',NULL,'Demo Kế hoạch điều trị (Chỉnh nha 4 bước) đồng bộ từng bước <-> Quy trình <-> Thu ngân | [Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-11-22]','2026-11-22 08:16:14','2026-11-26 09:31:29.951184','2026-11-22 08:01:14.000000',_binary '',_binary '\0'),(57,'VC94F51E1399A449E',16,1,64,'APPOINTMENT','2026-11-22 11:22:28','3',16,1,1,'WAITING_PAYMENT',NULL,'[Tự động kết chuyển chờ thanh toán do quá hạn ngày khám (2026-11-22)]','2026-11-22 11:22:28','2026-11-26 09:31:29.951184','2026-11-22 11:22:59.953032',_binary '\0',_binary '\0'),(58,'VE56DDB6702414CB7',4,1,65,'APPOINTMENT','2026-11-25 22:30:26','f',8,2,2,'COMPLETED','2026-11-25 23:03:47',NULL,'2026-11-25 22:30:26','2026-11-25 23:01:51.193729','2026-11-25 22:30:53.868696',_binary '\0',_binary '\0'),(59,'VD7D1C56AA0C84066',6,1,66,'APPOINTMENT','2026-11-25 22:34:53','g',9,2,2,'CANCELLED',NULL,'[Chờ tài nguyên: Chưa có phòng/ghế khả dụng] | [Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-11-25]','2026-11-25 22:34:53','2026-11-26 09:31:29.951184','2026-11-25 23:02:08.889883',_binary '\0',_binary '\0'),(60,'V8D577E91A48A49AA',30,1,67,'APPOINTMENT','2026-11-26 10:53:50','h',8,1,1,'CANCELLED',NULL,'[Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-11-26]','2026-11-26 10:53:50','2026-11-27 15:18:41.232031',NULL,_binary '\0',_binary '\0'),(61,'V0D6206262C9B4342',2,1,68,'APPOINTMENT','2026-11-28 16:06:38','đau cổ',8,1,1,'WAITING_PAYMENT',NULL,NULL,'2026-11-28 16:06:38','2026-11-28 17:49:24.738410','2026-11-28 17:45:05.343551',_binary '\0',_binary '\0'),(62,'VIS10048',33,499,NULL,'WALK_IN','2026-11-28 16:29:26','Khám và điều trị tại ghế theo yêu cầu',24,NULL,NULL,'COMPLETED','2026-11-28 16:30:41','Bệnh nhân hợp tác tốt, đã hoàn tất lấy cao răng và trám răng 46. Dặn tái khám sau 6 tháng.','2026-11-28 16:29:26','2026-11-28 16:30:37.977574','2026-11-28 16:29:25.973002',_binary '\0',_binary '\0'),(63,'VIS10049',37,499,NULL,'WALK_IN','2026-11-28 16:29:26','Khám và điều trị tại ghế theo yêu cầu',24,NULL,NULL,'COMPLETED','2026-11-28 16:30:42','Điều trị tủy răng 25 hoàn tất, đã hàn phục hồi. Hẹn tái khám kiểm tra sau 2 tuần.','2026-11-28 16:29:26','2026-11-28 16:30:38.209631','2026-11-28 16:29:26.299467',_binary '\0',_binary '\0'),(64,'VIS10050',34,499,NULL,'WALK_IN','2026-11-28 16:29:27','Khám và điều trị tại ghế theo yêu cầu',25,NULL,NULL,'COMPLETED','2026-11-28 16:30:41','Đã trám thẩm mỹ răng 16, khớp cắn ổn định, không cộm.','2026-11-28 16:29:27','2026-11-28 16:30:38.885775','2026-11-28 16:29:26.922681',_binary '\0',_binary '\0'),(65,'VIS10051',35,499,NULL,'WALK_IN','2026-11-28 16:29:27','Khám và điều trị tại ghế theo yêu cầu',26,NULL,NULL,'COMPLETED','2026-11-28 16:30:41','Đã vệ sinh cao răng toàn hàm, hướng dẫn vệ sinh răng miệng và dùng chỉ nha khoa.','2026-11-28 16:29:27','2026-11-28 16:30:39.497347','2026-11-28 16:29:27.375590',_binary '\0',_binary '\0'),(66,'VIS10052',36,499,NULL,'WALK_IN','2026-11-28 16:29:28','Khám và điều trị tại ghế theo yêu cầu',27,NULL,NULL,'COMPLETED','2026-11-28 16:30:42','Hoàn tất điều trị nội nha răng 36 và trám phục hồi. Dặn theo dõi và hẹn kiểm tra sau 1 tuần.','2026-11-28 16:29:28','2026-11-28 16:30:40.198664','2026-11-28 16:29:27.845424',_binary '\0',_binary '\0'),(67,'V10E37387990E4213',39,498,NULL,'WALK_IN','2026-11-28 16:40:29','khám răng',NULL,NULL,NULL,'CANCELLED',NULL,'[Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-11-28]','2026-11-28 16:40:29','2026-11-29 18:23:19.699850',NULL,_binary '\0',_binary '\0'),(68,'VF89C00F14DE6412C',38,499,NULL,'WALK_IN','2026-11-28 16:41:24','khám răng',NULL,NULL,NULL,'CANCELLED',NULL,'[Tạm hoàn gọi số: Chưa đủ phòng/ghế hoặc bác sĩ hợp lệ] | [Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-11-28]','2026-11-28 16:41:24','2026-11-29 18:23:19.699850',NULL,_binary '\0',_binary '\0'),(69,'V59D660AA0CEB4A93',40,499,NULL,'WALK_IN','2026-11-28 17:23:40','khám răng',24,8,8,'CANCELLED',NULL,'[Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-11-28]','2026-11-28 17:23:40','2026-11-29 18:23:19.699850','2026-11-28 17:25:11.641696',_binary '\0',_binary '\0'),(70,'V8C59AF8C092444D1',18,1,70,'APPOINTMENT','2026-11-28 17:44:19','28-11',8,1,1,'CANCELLED',NULL,'[Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-11-28]','2026-11-28 17:44:19','2026-11-29 18:23:19.699850','2026-11-28 18:00:09.800305',_binary '\0',_binary '\0'),(71,'VAC05ECC7E70744C5',37,1,71,'APPOINTMENT','2026-11-28 17:59:53','d',NULL,NULL,NULL,'CANCELLED',NULL,'[Chờ tài nguyên: Chưa có phòng/ghế khả dụng] | [Tự động đóng ca quá hạn chưa hoàn tất từ ngày 2026-11-28]','2026-11-28 17:59:53','2026-11-29 18:23:19.699850',NULL,_binary '\0',_binary '\0');
/*!40000 ALTER TABLE `visits` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `work_shifts`
--

DROP TABLE IF EXISTS `work_shifts`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `work_shifts` (
  `shift_id` bigint NOT NULL AUTO_INCREMENT,
  `branch_id` bigint DEFAULT NULL COMMENT 'NULL = ca áp dụng chung toàn chuỗi',
  `shift_code` varchar(20) NOT NULL,
  `shift_name` varchar(50) NOT NULL,
  `start_time` time NOT NULL,
  `end_time` time NOT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`shift_id`),
  UNIQUE KEY `uk_shift` (`branch_id`,`shift_code`),
  CONSTRAINT `fk_shift_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=19 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `work_shifts`
--

LOCK TABLES `work_shifts` WRITE;
/*!40000 ALTER TABLE `work_shifts` DISABLE KEYS */;
INSERT INTO `work_shifts` VALUES (1,2,'SANG','Ca sáng','08:00:00','12:00:00',1),(2,2,'CHIEU','Ca chiều','13:30:00','17:30:00',1),(3,2,'TOI','Ca tối','18:00:00','23:30:00',1),(4,1,'SANG','Ca sáng','08:00:00','12:00:00',1),(5,1,'CHIEU','Ca chiều','13:30:00','17:30:00',1),(6,1,'TOI','Ca tối','18:00:00','23:55:00',1),(10,498,'CA_SANG','Ca Sáng (08:00 - 12:00)','08:00:00','12:00:00',1),(11,498,'CA_CHIEU','Ca Chiều (13:30 - 17:30)','13:30:00','17:30:00',1),(12,498,'CA_TOI','Ca Tối (17:30 - 20:30)','17:30:00','20:30:00',1),(16,499,'SANG','Ca sáng','08:00:00','12:00:00',1),(17,499,'CHIEU','Ca chiều','13:30:00','17:30:00',1),(18,499,'TOI','Ca tối','18:00:00','20:30:00',1);
/*!40000 ALTER TABLE `work_shifts` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `workflow_executions`
--

DROP TABLE IF EXISTS `workflow_executions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `workflow_executions` (
  `execution_id` bigint NOT NULL AUTO_INCREMENT,
  `version_id` bigint NOT NULL,
  `visit_id` bigint NOT NULL,
  `profile_id` bigint NOT NULL,
  `branch_id` bigint NOT NULL,
  `current_step_id` bigint DEFAULT NULL,
  `status` enum('CANCELLED','COMPLETED','IN_PROGRESS','PAUSED') NOT NULL,
  `started_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `completed_at` datetime DEFAULT NULL,
  `plan_item_id` bigint DEFAULT NULL,
  `plan_stage_id` bigint DEFAULT NULL,
  PRIMARY KEY (`execution_id`),
  KEY `fk_we_ver` (`version_id`),
  KEY `fk_we_visit` (`visit_id`),
  KEY `fk_we_profile` (`profile_id`),
  KEY `fk_we_branch` (`branch_id`),
  KEY `fk_we_step` (`current_step_id`),
  KEY `FKkmqqyanac5b376wxjmc34rdld` (`plan_item_id`),
  KEY `FKlu8osn89ltwpbtfqtftlalroq` (`plan_stage_id`),
  CONSTRAINT `fk_we_branch` FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_we_profile` FOREIGN KEY (`profile_id`) REFERENCES `patient_profiles` (`profile_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_we_step` FOREIGN KEY (`current_step_id`) REFERENCES `clinical_workflow_steps` (`step_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_we_ver` FOREIGN KEY (`version_id`) REFERENCES `clinical_workflow_versions` (`version_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_we_visit` FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE CASCADE,
  CONSTRAINT `FKkmqqyanac5b376wxjmc34rdld` FOREIGN KEY (`plan_item_id`) REFERENCES `treatment_plan_items` (`plan_item_id`),
  CONSTRAINT `FKlu8osn89ltwpbtfqtftlalroq` FOREIGN KEY (`plan_stage_id`) REFERENCES `treatment_plan_stages` (`stage_id`)
) ENGINE=InnoDB AUTO_INCREMENT=16 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `workflow_executions`
--

LOCK TABLES `workflow_executions` WRITE;
/*!40000 ALTER TABLE `workflow_executions` DISABLE KEYS */;
INSERT INTO `workflow_executions` VALUES (1,2,23,16,1,5,'COMPLETED','2026-11-12 18:14:06','2026-11-12 18:59:06',NULL,NULL),(2,3,50,21,1,9,'IN_PROGRESS','2026-11-22 07:32:41',NULL,NULL,NULL),(3,3,51,22,1,7,'IN_PROGRESS','2026-11-22 07:52:41',NULL,NULL,NULL),(4,2,52,23,1,5,'IN_PROGRESS','2026-11-22 07:57:41',NULL,NULL,NULL),(5,3,49,20,1,NULL,'COMPLETED','2026-11-22 09:20:17','2026-11-22 09:50:23',NULL,NULL),(6,3,49,20,1,9,'IN_PROGRESS','2026-11-22 09:26:53',NULL,75,51),(7,10,52,23,1,31,'IN_PROGRESS','2026-11-22 11:11:59',NULL,83,53),(8,12,57,16,1,38,'IN_PROGRESS','2026-11-22 14:03:15',NULL,93,57),(9,15,57,16,1,48,'IN_PROGRESS','2026-11-22 14:18:10',NULL,101,60),(11,4,58,4,1,11,'IN_PROGRESS','2026-11-25 22:49:30',NULL,112,64),(12,17,58,4,1,NULL,'COMPLETED','2026-11-25 22:57:24','2026-11-25 23:00:17',110,63),(13,17,69,40,499,54,'IN_PROGRESS','2026-11-28 17:27:20',NULL,131,72),(14,13,61,2,1,40,'IN_PROGRESS','2026-11-28 17:48:33',NULL,135,74),(15,13,70,18,1,40,'IN_PROGRESS','2026-11-28 18:00:22',NULL,141,77);
/*!40000 ALTER TABLE `workflow_executions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `workflow_step_executions`
--

DROP TABLE IF EXISTS `workflow_step_executions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `workflow_step_executions` (
  `step_execution_id` bigint NOT NULL AUTO_INCREMENT,
  `execution_id` bigint NOT NULL,
  `step_id` bigint NOT NULL,
  `status` enum('COMPLETED','IN_PROGRESS','PAUSED','PENDING','SKIPPED') NOT NULL,
  `assigned_staff_id` bigint DEFAULT NULL,
  `started_at` datetime DEFAULT NULL,
  `completed_at` datetime DEFAULT NULL,
  `result_note` text,
  `result_data` json DEFAULT NULL,
  `approved_by` bigint DEFAULT NULL,
  `approved_at` datetime DEFAULT NULL,
  `step_order` int DEFAULT NULL,
  PRIMARY KEY (`step_execution_id`),
  UNIQUE KEY `uk_wse` (`execution_id`,`step_id`),
  KEY `fk_wse_step` (`step_id`),
  KEY `fk_wse_staff` (`assigned_staff_id`),
  CONSTRAINT `fk_wse_exec` FOREIGN KEY (`execution_id`) REFERENCES `workflow_executions` (`execution_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_wse_staff` FOREIGN KEY (`assigned_staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_wse_step` FOREIGN KEY (`step_id`) REFERENCES `clinical_workflow_steps` (`step_id`) ON DELETE RESTRICT
) ENGINE=InnoDB AUTO_INCREMENT=56 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `workflow_step_executions`
--

LOCK TABLES `workflow_step_executions` WRITE;
/*!40000 ALTER TABLE `workflow_step_executions` DISABLE KEYS */;
INSERT INTO `workflow_step_executions` VALUES (1,1,4,'COMPLETED',9,'2026-11-12 18:19:06','2026-11-12 18:54:06','Đã hoàn tất bước theo đúng quy trình chuẩn.','{\"ok\": true}',NULL,NULL,NULL),(2,1,5,'COMPLETED',9,'2026-11-12 18:19:06','2026-11-12 18:54:06','Đã hoàn tất bước theo đúng quy trình chuẩn.','{\"ok\": true}',NULL,NULL,NULL),(4,2,7,'COMPLETED',17,'2026-11-22 07:37:41','2026-11-22 07:47:41','Cùi răng 16 hoàn thiện bờ vai rõ, nướu xung quanh hồng hào, gõ dọc không đau.','{\"teeth\": [\"16\"], \"reason\": \"Gắn mão sứ bảo vệ răng 16 sau điều trị nội nha\", \"examNotes\": \"Cùi răng 16 hoàn thiện bờ vai rõ, nướu xung quanh hồng hào, gõ dọc không đau.\"}',NULL,NULL,1),(5,2,8,'COMPLETED',17,'2026-11-22 07:42:41','2026-11-22 07:52:41','3 ống tủy răng 16 trám bít đặc, chiều dài chuẩn, vùng quanh chóp sạch không có tiêu xương.','{\"teeth\": [\"16\"], \"xrayNotes\": \"3 ống tủy răng 16 trám bít đặc, chiều dài chuẩn, vùng quanh chóp sạch không có tiêu xương.\"}',NULL,NULL,2),(6,2,9,'IN_PROGRESS',17,'2026-11-22 07:47:41',NULL,NULL,'{\"teeth\": [\"16\"], \"custom\": {}, \"laboId\": 11, \"laboOrderCode\": \"LAB-2026-016\", \"prostheticNotes\": \"\"}',NULL,NULL,3),(7,2,10,'PENDING',17,'2026-11-22 07:52:41',NULL,NULL,'{\"teeth\": [\"16\"], \"materialUsed\": \"Xi măng gắn tự dán\", \"procedureNotes\": \"\"}',NULL,NULL,4),(8,3,7,'IN_PROGRESS',18,'2026-11-22 07:37:41',NULL,NULL,'{\"teeth\": [\"36\"], \"reason\": \"Phục hình mão toàn sứ sau điều trị tủy R36\", \"examNotes\": \"\"}',NULL,NULL,1),(9,3,8,'PENDING',18,'2026-11-22 07:42:41',NULL,NULL,'{\"teeth\": [\"36\"]}',NULL,NULL,2),(10,3,9,'PENDING',18,'2026-11-22 07:47:41',NULL,NULL,'{\"teeth\": [\"36\"], \"custom\": {}, \"laboId\": 12, \"laboOrderCode\": \"LAB-2026-036\"}',NULL,NULL,3),(11,3,10,'PENDING',18,'2026-11-22 07:52:41',NULL,NULL,'{\"teeth\": [\"36\"]}',NULL,NULL,4),(12,4,4,'COMPLETED',17,'2026-11-22 07:37:41','2026-11-22 07:47:41','Phim X-quang XQ-48-001 cho thấy răng 48 mọc lệch ngang 90° sát ống thần kinh.','{\"teeth\": [\"48\"], \"xrayNotes\": \"Răng 48 mọc lệch ngang 90° sát ống thần kinh răng dưới (XQ-48-001).\"}',NULL,NULL,1),(13,4,5,'IN_PROGRESS',17,'2026-11-22 07:42:41',NULL,'Gây tê vùng, chia cắt thân chân răng lấy trọn vẹn R48, khâu 2 mũi.','{\"teeth\": [\"48\"], \"anesthesia\": \"Gây tê gai Spix Lidocain 2%\", \"materialUsed\": \"Chỉ khâu 4.0, Bơm rửa Betadine\", \"procedureNotes\": \"Gây tê vùng, chia cắt thân chân răng lấy trọn vẹn R48, khâu 2 mũi.\"}',NULL,NULL,2),(19,5,7,'COMPLETED',3,'2026-11-22 09:20:50','2026-11-22 09:20:50',NULL,'{\"teeth\": [\"24\"], \"custom\": {}, \"sessions\": [{\"note\": null, \"time\": \"22/11/2026 09:20\", \"action\": \"COMPLETE\", \"values\": {\"teeth\": [\"24\"], \"custom\": {}}, \"visitId\": 49, \"staffName\": \"admin1\", \"visitCode\": \"V7E76387E45694F91\"}]}',NULL,NULL,1),(20,5,8,'COMPLETED',3,'2026-11-22 09:27:16','2026-11-22 09:50:11',NULL,'{\"teeth\": [], \"custom\": {}, \"sessions\": [{\"note\": null, \"time\": \"22/11/2026 09:50\", \"action\": \"COMPLETE\", \"values\": {\"teeth\": [], \"custom\": {}}, \"visitId\": 47, \"staffName\": \"admin1\", \"visitCode\": \"V23203A2050E74C42\"}]}',NULL,NULL,2),(21,5,9,'COMPLETED',3,'2026-11-22 09:50:19','2026-11-22 09:50:19',NULL,'{\"teeth\": [], \"custom\": {\"cf-do-khit\": \"Đạt\"}, \"sessions\": [{\"note\": null, \"time\": \"22/11/2026 09:50\", \"action\": \"COMPLETE\", \"values\": {\"teeth\": [], \"custom\": {\"cf-do-khit\": \"Đạt\"}}, \"visitId\": 47, \"staffName\": \"admin1\", \"visitCode\": \"V23203A2050E74C42\"}]}',NULL,NULL,3),(22,5,10,'COMPLETED',3,'2026-11-22 09:50:23','2026-11-22 09:50:23',NULL,'{\"teeth\": [], \"custom\": {}, \"sessions\": [{\"note\": null, \"time\": \"22/11/2026 09:50\", \"action\": \"COMPLETE\", \"values\": {\"teeth\": [], \"custom\": {}}, \"visitId\": 47, \"staffName\": \"admin1\", \"visitCode\": \"V23203A2050E74C42\"}]}',NULL,NULL,4),(23,6,7,'COMPLETED',3,'2026-11-22 10:07:42','2026-11-22 10:07:42',NULL,'{\"teeth\": [\"Toàn\", \"hàm\"], \"custom\": {}, \"sessions\": [{\"note\": null, \"time\": \"22/11/2026 10:07\", \"action\": \"COMPLETE\", \"values\": {\"teeth\": [\"Toàn\", \"hàm\"], \"custom\": {}}, \"visitId\": 47, \"staffName\": \"admin1\", \"visitCode\": \"V23203A2050E74C42\"}]}',NULL,NULL,1),(24,6,8,'COMPLETED',3,'2026-11-22 10:08:25','2026-11-22 10:08:25',NULL,'{\"teeth\": [\"Toàn\", \"hàm\"], \"custom\": {}, \"sessions\": [{\"note\": null, \"time\": \"22/11/2026 10:08\", \"action\": \"COMPLETE\", \"values\": {\"teeth\": [\"Toàn\", \"hàm\"], \"custom\": {}}, \"visitId\": 47, \"staffName\": \"admin1\", \"visitCode\": \"V23203A2050E74C42\"}]}',NULL,NULL,2),(25,6,9,'IN_PROGRESS',3,'2026-11-22 10:09:42',NULL,NULL,'{\"teeth\": [\"Toàn\", \"hàm\"], \"custom\": {}, \"sessions\": [{\"note\": null, \"time\": \"22/11/2026 10:09\", \"action\": \"SAVE_DRAFT\", \"values\": {\"teeth\": [\"Toàn\", \"hàm\"], \"custom\": {}}, \"visitId\": 47, \"staffName\": \"admin1\", \"visitCode\": \"V23203A2050E74C42\"}]}',NULL,NULL,3),(26,6,10,'PENDING',NULL,NULL,NULL,NULL,'{\"teeth\": [\"Toàn\", \"hàm\"]}',NULL,NULL,4),(27,2,20,'PENDING',NULL,NULL,NULL,NULL,NULL,NULL,NULL,5),(28,7,29,'COMPLETED',3,'2026-11-22 11:12:11','2026-11-22 11:12:11',NULL,'{\"teeth\": [\"Toàn\", \"hàm\"], \"custom\": {}, \"sessions\": [{\"note\": null, \"time\": \"22/11/2026 11:12\", \"action\": \"COMPLETE\", \"values\": {\"teeth\": [\"Toàn\", \"hàm\"], \"custom\": {}}, \"visitId\": 52, \"staffName\": \"admin1\", \"visitCode\": \"VIS-DEMO-4803\"}]}',NULL,NULL,1),(29,7,30,'COMPLETED',3,'2026-11-22 11:12:29','2026-11-22 11:12:29',NULL,'{\"teeth\": [\"Toàn\", \"hàm\"], \"custom\": {}, \"sessions\": [{\"note\": null, \"time\": \"22/11/2026 11:12\", \"action\": \"COMPLETE\", \"values\": {\"teeth\": [\"Toàn\", \"hàm\"], \"custom\": {}}, \"visitId\": 52, \"staffName\": \"admin1\", \"visitCode\": \"VIS-DEMO-4803\"}]}',NULL,NULL,2),(30,7,31,'PENDING',NULL,NULL,NULL,NULL,'{\"teeth\": [\"Toàn\", \"hàm\"]}',NULL,NULL,3),(31,7,32,'PENDING',NULL,NULL,NULL,NULL,'{\"teeth\": [\"Toàn\", \"hàm\"]}',NULL,NULL,4),(32,8,36,'COMPLETED',16,'2026-11-22 14:03:26','2026-11-22 14:03:26',NULL,'{\"teeth\": [\"Toàn\", \"hàm\"], \"custom\": {}, \"sessions\": [{\"note\": null, \"time\": \"22/11/2026 14:03\", \"action\": \"COMPLETE\", \"values\": {\"teeth\": [\"Toàn\", \"hàm\"], \"custom\": {}}, \"visitId\": 57, \"staffName\": \"bacsi_huy 2\", \"visitCode\": \"VC94F51E1399A449E\"}]}',NULL,NULL,1),(33,8,37,'COMPLETED',16,'2026-11-22 14:03:56','2026-11-22 14:04:28',NULL,'{\"teeth\": [\"Toàn\", \"hàm\"], \"custom\": {}, \"sessions\": [{\"note\": null, \"time\": \"22/11/2026 14:04\", \"action\": \"COMPLETE\", \"values\": {\"teeth\": [\"Toàn\", \"hàm\"], \"custom\": {}}, \"visitId\": 57, \"staffName\": \"bacsi_huy 2\", \"visitCode\": \"VC94F51E1399A449E\"}]}',NULL,NULL,2),(34,8,38,'PENDING',NULL,NULL,NULL,NULL,'{\"teeth\": [\"Toàn\", \"hàm\"]}',NULL,NULL,3),(35,8,39,'PENDING',NULL,NULL,NULL,NULL,'{\"teeth\": [\"Toàn\", \"hàm\"]}',NULL,NULL,4),(36,9,46,'COMPLETED',16,'2026-11-22 14:18:49','2026-11-22 14:18:49',NULL,'{\"teeth\": [\"Toàn\", \"hàm\"], \"custom\": {}, \"sessions\": [{\"note\": null, \"time\": \"22/11/2026 14:18\", \"action\": \"COMPLETE\", \"values\": {\"teeth\": [\"Toàn\", \"hàm\"], \"custom\": {}}, \"visitId\": 57, \"staffName\": \"bacsi_huy 2\", \"visitCode\": \"VC94F51E1399A449E\"}]}',NULL,NULL,1),(37,9,47,'COMPLETED',16,'2026-11-22 14:19:27','2026-11-22 14:19:27',NULL,'{\"teeth\": [\"Toàn\", \"hàm\"], \"custom\": {}, \"sessions\": [{\"note\": null, \"time\": \"22/11/2026 14:19\", \"action\": \"COMPLETE\", \"values\": {\"teeth\": [\"Toàn\", \"hàm\"], \"custom\": {}}, \"visitId\": 57, \"staffName\": \"bacsi_huy 2\", \"visitCode\": \"VC94F51E1399A449E\"}]}',NULL,NULL,2),(38,9,48,'PENDING',NULL,NULL,NULL,NULL,'{\"teeth\": [\"Toàn\", \"hàm\"]}',NULL,NULL,3),(39,9,49,'PENDING',NULL,NULL,NULL,NULL,'{\"teeth\": [\"Toàn\", \"hàm\"]}',NULL,NULL,4),(43,11,11,'PENDING',NULL,NULL,NULL,NULL,'{\"teeth\": [\"Toàn hàm\"], \"prefilled\": true}',NULL,NULL,1),(44,12,54,'COMPLETED',3,'2026-11-25 23:00:00','2026-11-25 23:00:00',NULL,'{\"teeth\": [\"Toàn hàm\"], \"custom\": {}, \"sessions\": [{\"note\": null, \"time\": \"25/11/2026 23:00\", \"action\": \"COMPLETE\", \"values\": {\"teeth\": [\"Toàn hàm\"], \"custom\": {}, \"prefilled\": true}, \"visitId\": 58, \"staffName\": \"admin1\", \"visitCode\": \"VE56DDB6702414CB7\"}], \"prefilled\": true}',NULL,NULL,1),(45,12,55,'COMPLETED',3,'2026-11-25 23:00:13','2026-11-25 23:00:13',NULL,'{\"teeth\": [\"Toàn hàm\"], \"custom\": {}, \"sessions\": [{\"note\": null, \"time\": \"25/11/2026 23:00\", \"action\": \"COMPLETE\", \"values\": {\"teeth\": [\"Toàn hàm\"], \"custom\": {}, \"prefilled\": true, \"xrayOrderId\": 18, \"paraclinicalOrderItemId\": 30}, \"visitId\": 58, \"staffName\": \"admin1\", \"visitCode\": \"VE56DDB6702414CB7\"}], \"prefilled\": true, \"xrayOrderId\": 18, \"paraclinicalOrderItemId\": 30}',NULL,NULL,2),(46,12,56,'COMPLETED',3,'2026-11-25 23:00:17','2026-11-25 23:00:17',NULL,'{\"teeth\": [\"Toàn hàm\"], \"custom\": {}, \"sessions\": [{\"note\": null, \"time\": \"25/11/2026 23:00\", \"action\": \"COMPLETE\", \"values\": {\"teeth\": [\"Toàn hàm\"], \"custom\": {}, \"prefilled\": true}, \"visitId\": 58, \"staffName\": \"admin1\", \"visitCode\": \"VE56DDB6702414CB7\"}], \"prefilled\": true}',NULL,NULL,3),(47,13,54,'PENDING',NULL,NULL,NULL,NULL,'{\"teeth\": [\"Toàn hàm\"], \"prefilled\": true}',NULL,NULL,1),(48,13,55,'PENDING',NULL,NULL,NULL,NULL,'{\"teeth\": [\"Toàn hàm\"], \"prefilled\": true}',NULL,NULL,2),(49,13,56,'PENDING',NULL,NULL,NULL,NULL,'{\"teeth\": [\"Toàn hàm\"], \"prefilled\": true}',NULL,NULL,3),(50,14,40,'PENDING',NULL,NULL,NULL,NULL,'{\"teeth\": [\"Toàn hàm\"], \"prefilled\": true}',NULL,NULL,1),(51,14,41,'PENDING',NULL,NULL,NULL,NULL,'{\"teeth\": [\"Toàn hàm\"], \"prefilled\": true}',NULL,NULL,2),(52,14,42,'PENDING',NULL,NULL,NULL,NULL,'{\"teeth\": [\"Toàn hàm\"], \"prefilled\": true}',NULL,NULL,3),(53,15,40,'PENDING',NULL,NULL,NULL,NULL,'{\"teeth\": [\"Toàn hàm\"], \"prefilled\": true}',NULL,NULL,1),(54,15,41,'PENDING',NULL,NULL,NULL,NULL,'{\"teeth\": [\"Toàn hàm\"], \"prefilled\": true}',NULL,NULL,2),(55,15,42,'PENDING',NULL,NULL,NULL,NULL,'{\"teeth\": [\"Toàn hàm\"], \"prefilled\": true}',NULL,NULL,3);
/*!40000 ALTER TABLE `workflow_step_executions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping routines for database 'cv_dcms_db'
--
/*!50003 DROP PROCEDURE IF EXISTS `huy_reset19_optional_20261114` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` PROCEDURE `huy_reset19_optional_20261114`(IN p_table VARCHAR(64), IN p_sql LONGTEXT)
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables
               WHERE table_schema = DATABASE() AND table_name = p_table AND table_type = 'BASE TABLE') THEN
        SET @reset19_sql = p_sql;
        PREPARE reset19_stmt FROM @reset19_sql;
        EXECUTE reset19_stmt;
        DEALLOCATE PREPARE reset19_stmt;
    END IF;
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP PROCEDURE IF EXISTS `sp_upgrade_v13_bank_accounts` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` PROCEDURE `sp_upgrade_v13_bank_accounts`()
BEGIN
    DECLARE v_schema VARCHAR(64);
    SET v_schema = DATABASE();

    -- =========================================================================
    -- 1. BẢNG branch_bank_accounts (Tạo bảng hoặc tự bổ sung cột còn thiếu)
    -- =========================================================================
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.TABLES 
        WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'branch_bank_accounts'
    ) THEN
        CREATE TABLE branch_bank_accounts (
            account_id BIGINT AUTO_INCREMENT PRIMARY KEY,
            branch_id BIGINT NOT NULL,
            bank_bin VARCHAR(20) NOT NULL COMMENT 'Mã BIN ngân hàng VietQR (VD: 970436)',
            bank_name VARCHAR(100) NOT NULL COMMENT 'Tên ngân hàng (VD: Vietcombank)',
            bank_short_name VARCHAR(50) NULL COMMENT 'Tên viết tắt (VD: VCB, MB, TCB)',
            account_number VARCHAR(50) NOT NULL COMMENT 'Số tài khoản ngân hàng',
            account_holder_name VARCHAR(150) NOT NULL COMMENT 'Tên chủ tài khoản (in hoa không dấu)',
            is_default BOOLEAN NOT NULL DEFAULT FALSE COMMENT 'Tối đa 1 tài khoản mặc định/chi nhánh',
            is_active BOOLEAN NOT NULL DEFAULT TRUE COMMENT 'Trạng thái hoạt động',
            notes VARCHAR(255) NULL COMMENT 'Ghi chú',
            created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
            updated_at DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
            default_branch_id BIGINT GENERATED ALWAYS AS (CASE WHEN is_default = 1 THEN branch_id ELSE NULL END) STORED,
            INDEX idx_bba_branch_active (branch_id, is_active),
            UNIQUE KEY uk_bba_default_branch (default_branch_id),
            CONSTRAINT fk_bba_branch FOREIGN KEY (branch_id) REFERENCES branches(branch_id) ON DELETE RESTRICT
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
    ELSE
        -- Nếu bảng đã tồn tại nhưng thiếu các cột, bổ sung độc lập từng cột
        IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'branch_bank_accounts' AND COLUMN_NAME = 'bank_bin') THEN
            ALTER TABLE branch_bank_accounts ADD COLUMN bank_bin VARCHAR(20) NOT NULL COMMENT 'Mã BIN ngân hàng VietQR';
        END IF;

        IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'branch_bank_accounts' AND COLUMN_NAME = 'bank_name') THEN
            ALTER TABLE branch_bank_accounts ADD COLUMN bank_name VARCHAR(100) NOT NULL COMMENT 'Tên ngân hàng';
        END IF;

        IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'branch_bank_accounts' AND COLUMN_NAME = 'bank_short_name') THEN
            ALTER TABLE branch_bank_accounts ADD COLUMN bank_short_name VARCHAR(50) NULL COMMENT 'Tên viết tắt';
        END IF;

        IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'branch_bank_accounts' AND COLUMN_NAME = 'account_number') THEN
            ALTER TABLE branch_bank_accounts ADD COLUMN account_number VARCHAR(50) NOT NULL COMMENT 'Số tài khoản';
        END IF;

        IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'branch_bank_accounts' AND COLUMN_NAME = 'account_holder_name') THEN
            ALTER TABLE branch_bank_accounts ADD COLUMN account_holder_name VARCHAR(150) NOT NULL COMMENT 'Tên chủ tài khoản';
        END IF;

        IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'branch_bank_accounts' AND COLUMN_NAME = 'is_default') THEN
            ALTER TABLE branch_bank_accounts ADD COLUMN is_default BOOLEAN NOT NULL DEFAULT FALSE;
        END IF;

        IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'branch_bank_accounts' AND COLUMN_NAME = 'is_active') THEN
            ALTER TABLE branch_bank_accounts ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE;
        END IF;

        IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'branch_bank_accounts' AND COLUMN_NAME = 'notes') THEN
            ALTER TABLE branch_bank_accounts ADD COLUMN notes VARCHAR(255) NULL;
        END IF;

        IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'branch_bank_accounts' AND COLUMN_NAME = 'created_at') THEN
            ALTER TABLE branch_bank_accounts ADD COLUMN created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
        END IF;

        IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'branch_bank_accounts' AND COLUMN_NAME = 'updated_at') THEN
            ALTER TABLE branch_bank_accounts ADD COLUMN updated_at DATETIME NULL ON UPDATE CURRENT_TIMESTAMP;
        END IF;

        -- Generated Column default_branch_id
        IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'branch_bank_accounts' AND COLUMN_NAME = 'default_branch_id') THEN
            ALTER TABLE branch_bank_accounts ADD COLUMN default_branch_id BIGINT GENERATED ALWAYS AS (CASE WHEN is_default = 1 THEN branch_id ELSE NULL END) STORED;
        END IF;

        -- Chỉ mục tìm kiếm theo chi nhánh & trạng thái
        IF NOT EXISTS (SELECT 1 FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'branch_bank_accounts' AND INDEX_NAME = 'idx_bba_branch_active') THEN
            CREATE INDEX idx_bba_branch_active ON branch_bank_accounts(branch_id, is_active);
        END IF;

        -- Ràng buộc Unique: Tối đa 1 tài khoản mặc định/chi nhánh
        IF NOT EXISTS (SELECT 1 FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'branch_bank_accounts' AND INDEX_NAME = 'uk_bba_default_branch') THEN
            ALTER TABLE branch_bank_accounts ADD UNIQUE KEY uk_bba_default_branch (default_branch_id);
        END IF;

        -- Khóa ngoại tới bảng branches
        IF NOT EXISTS (SELECT 1 FROM information_schema.TABLE_CONSTRAINTS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'branch_bank_accounts' AND CONSTRAINT_NAME = 'fk_bba_branch') THEN
            ALTER TABLE branch_bank_accounts ADD CONSTRAINT fk_bba_branch FOREIGN KEY (branch_id) REFERENCES branches(branch_id) ON DELETE RESTRICT;
        END IF;
    END IF;

    -- =========================================================================
    -- 2. BẢNG payments: Kiểm tra và bổ sung độc lập từng cột snapshot ngân hàng
    -- =========================================================================
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'payments' AND COLUMN_NAME = 'bank_account_id') THEN
        ALTER TABLE payments ADD COLUMN bank_account_id BIGINT NULL;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'payments' AND COLUMN_NAME = 'bank_bin') THEN
        ALTER TABLE payments ADD COLUMN bank_bin VARCHAR(20) NULL;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'payments' AND COLUMN_NAME = 'bank_name') THEN
        ALTER TABLE payments ADD COLUMN bank_name VARCHAR(100) NULL;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'payments' AND COLUMN_NAME = 'bank_account_number') THEN
        ALTER TABLE payments ADD COLUMN bank_account_number VARCHAR(50) NULL;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'payments' AND COLUMN_NAME = 'bank_account_holder') THEN
        ALTER TABLE payments ADD COLUMN bank_account_holder VARCHAR(150) NULL;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'payments' AND COLUMN_NAME = 'expected_transfer_content') THEN
        ALTER TABLE payments ADD COLUMN expected_transfer_content VARCHAR(100) NULL;
    END IF;

    -- =========================================================================
    -- 3. CHỈ MỤC & KHÓA NGOẠI TRÊN BẢNG payments
    -- =========================================================================
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS 
        WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'payments' AND INDEX_NAME = 'idx_pmt_bank_account'
    ) THEN
        CREATE INDEX idx_pmt_bank_account ON payments(bank_account_id);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.TABLE_CONSTRAINTS
        WHERE TABLE_SCHEMA = v_schema AND TABLE_NAME = 'payments' AND CONSTRAINT_NAME = 'fk_pmt_bank_account'
    ) THEN
        ALTER TABLE payments 
        ADD CONSTRAINT fk_pmt_bank_account 
        FOREIGN KEY (bank_account_id) REFERENCES branch_bank_accounts(account_id) ON DELETE RESTRICT;
    END IF;

END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;

--
-- Final view structure for view `v_branch_low_stock_alerts`
--

/*!50001 DROP VIEW IF EXISTS `v_branch_low_stock_alerts`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_0900_ai_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 DEFINER=`root`@`localhost` SQL SECURITY DEFINER */
/*!50001 VIEW `v_branch_low_stock_alerts` AS select `b`.`branch_id` AS `branch_id`,`b`.`branch_name` AS `branch_name`,`m`.`material_id` AS `material_id`,`m`.`material_code` AS `material_code`,`m`.`material_name` AS `material_name`,`m`.`unit` AS `unit`,`bi`.`current_stock` AS `current_stock`,`m`.`min_stock_threshold` AS `min_stock_threshold`,(`m`.`min_stock_threshold` - `bi`.`current_stock`) AS `shortage_quantity` from ((`branch_inventory` `bi` join `branches` `b` on((`bi`.`branch_id` = `b`.`branch_id`))) join `materials` `m` on((`bi`.`material_id` = `m`.`material_id`))) where ((`bi`.`current_stock` <= `m`.`min_stock_threshold`) and (`m`.`is_active` = 1) and (`b`.`is_active` = 1)) */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;

--
-- Final view structure for view `v_patient_debt_summary`
--

/*!50001 DROP VIEW IF EXISTS `v_patient_debt_summary`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_0900_ai_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 DEFINER=`root`@`localhost` SQL SECURITY DEFINER */
/*!50001 VIEW `v_patient_debt_summary` AS select `p`.`profile_id` AS `profile_id`,`p`.`patient_code` AS `patient_code`,`p`.`full_name` AS `full_name`,`p`.`phone_number` AS `phone_number`,`p`.`preferred_branch_id` AS `preferred_branch_id`,count(`i`.`invoice_id`) AS `total_unpaid_invoices`,coalesce(sum(`i`.`total_amount`),0) AS `total_billed_amount`,coalesce(sum(`i`.`paid_amount`),0) AS `total_paid_amount`,coalesce(sum(`i`.`remaining_debt`),0) AS `total_outstanding_debt`,max(`i`.`issued_at`) AS `latest_invoice_date` from (`patient_profiles` `p` join `invoices` `i` on((`p`.`profile_id` = `i`.`profile_id`))) where (`i`.`payment_status` in ('UNPAID','PARTIAL')) group by `p`.`profile_id`,`p`.`patient_code`,`p`.`full_name`,`p`.`phone_number`,`p`.`preferred_branch_id` */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-11-29 21:55:52
