name := """catalog-service"""
organization := "com.example"

version := "1.0-SNAPSHOT"

lazy val root = (project in file(".")).enablePlugins(PlayJava)

scalaVersion := "2.13.18"

Compile / unmanagedSourceDirectories += baseDirectory.value.getParentFile / "shared" / "src" / "main" / "java"

libraryDependencies += guice
libraryDependencies += "com.auth0" % "java-jwt" % "4.4.0"

// Thư viện Consul để phát hiện và đăng ký dịch vụ.
libraryDependencies += "com.ecwid.consul" % "consul-api" % "1.4.5"

// Cơ sở dữ liệu.
libraryDependencies += "com.microsoft.sqlserver" % "mssql-jdbc" % "12.2.0.jre11"
libraryDependencies += javaJdbc
libraryDependencies += "com.h2database" % "h2" % "2.3.232" % Test
libraryDependencies += "org.mockito" % "mockito-core" % "5.5.0" % Test

// Xử lý tệp Excel/CSV.
libraryDependencies += "org.apache.poi" % "poi" % "5.2.3"
libraryDependencies += "org.apache.poi" % "poi-ooxml" % "5.2.3"

// Đợt 1: Cổng mặc định cho catalog-service (9002, instance 1), instance 2 chạy 9012
PlayKeys.playDefaultPort := 9002
