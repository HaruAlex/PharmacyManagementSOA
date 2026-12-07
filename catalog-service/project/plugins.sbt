// Plugin Play.
addSbtPlugin("org.playframework" % "sbt-plugin" % "3.0.12")

// Khai báo công cụ tạo khung mã mẫu (nằm trong thư mục .g8).
// http://www.foundweekends.org/giter8/scaffolding.html
// Chạy lệnh sau để tạo khung mã mẫu: sbt "g8Scaffold form"
addSbtPlugin("org.foundweekends.giter8" % "sbt-giter8-scaffold" % "0.18.0")
addSbtPlugin("com.github.sbt" % "sbt-eclipse" % "6.2.0")