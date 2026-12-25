name := """ai-service"""
organization := "com.example"

version := "1.0-SNAPSHOT"

lazy val root = (project in file(".")).enablePlugins(PlayJava)

scalaVersion := "2.13.18"

Compile / unmanagedSourceDirectories += baseDirectory.value.getParentFile / "shared" / "src" / "main" / "java"

libraryDependencies += guice
libraryDependencies += ws
libraryDependencies += javaJdbc

// Consul Client - Service Discovery & Registration
libraryDependencies += "com.ecwid.consul" % "consul-api" % "1.4.5"

// JWT Verification (shared JwtAuthenticationFilter)
libraryDependencies += "com.auth0" % "java-jwt" % "4.4.0"

// SQL Server JDBC Driver
libraryDependencies += "com.microsoft.sqlserver" % "mssql-jdbc" % "12.2.0.jre11"

// Document Parsers (DOCX & PDF text extraction)
libraryDependencies += "org.apache.poi" % "poi" % "5.2.3"
libraryDependencies += "org.apache.poi" % "poi-ooxml" % "5.2.3"
libraryDependencies += "org.apache.pdfbox" % "pdfbox" % "2.0.32"

// Testing (JUnit 5 via JupiterTestsTest bridge)
libraryDependencies += "org.junit.jupiter" % "junit-jupiter" % "5.10.0" % Test
libraryDependencies += "org.junit.platform" % "junit-platform-launcher" % "1.10.0" % Test
libraryDependencies += "org.mockito" % "mockito-core" % "5.11.0" % Test
libraryDependencies += "org.assertj" % "assertj-core" % "3.24.2" % Test

// Cổng mặc định cho ai-service (9007 instance 1, 9017 instance 2)
PlayKeys.playDefaultPort := 9007
