name := """auth-service"""
organization := "com.example"

version := "1.0-SNAPSHOT"

lazy val root = (project in file(".")).enablePlugins(PlayJava)

scalaVersion := "2.13.18"

libraryDependencies += guice

// Consul Client - Service Discovery & Registration (Đợt 2)
libraryDependencies += "com.ecwid.consul" % "consul-api" % "1.4.5"

// Database
libraryDependencies += "com.microsoft.sqlserver" % "mssql-jdbc" % "12.2.0.jre11"
libraryDependencies += javaJdbc
libraryDependencies += "org.mindrot" % "jbcrypt" % "0.4"

Compile / unmanagedSources += baseDirectory.value.getParentFile / "shared" / "security" / "JwtToken.java"
Compile / unmanagedSources += baseDirectory.value.getParentFile / "shared" / "security" / "AuthorizationException.java"
Compile / unmanagedSources += baseDirectory.value.getParentFile / "shared" / "security" / "RequestSecurity.java"

// Đợt 1: Cổng mặc định cho auth-service (9001, instance 1), instance 2 chạy 9011
PlayKeys.playDefaultPort := 9001
