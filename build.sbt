val scala213 = "2.13.18"
val scala3 = "3.3.9" // the Scala 3 LTS, so the library works for every Scala 3 user

ThisBuild / organization := "com.coinlore"
ThisBuild / version := "1.0.0"
ThisBuild / versionScheme := Some("early-semver")
ThisBuild / scalaVersion := scala3
ThisBuild / crossScalaVersions := Seq(scala3, scala213)
ThisBuild / homepage := Some(url("https://github.com/coinlore/coinlore-crypto-api-scala"))
ThisBuild / licenses := Seq("MIT" -> url("https://opensource.org/licenses/MIT"))
ThisBuild / scmInfo := Some(
  ScmInfo(
    url("https://github.com/coinlore/coinlore-crypto-api-scala"),
    "scm:git:https://github.com/coinlore/coinlore-crypto-api-scala.git"
  )
)
ThisBuild / developers := List(
  Developer("coinlore", "CoinLore", "contact@coinlore.com", url("https://www.coinlore.com"))
)

lazy val root = (project in file("."))
  .settings(
    name := "coinlore-crypto-api-scala",
    description := "Free cryptocurrency API for Scala: live prices, history, technicals and forecasts for " +
      "15,000+ coins from the CoinLore API v2. No API key or registration required.",
    libraryDependencies += "org.scalameta" %% "munit" % "1.3.6" % Test,
    scalacOptions ++= Seq("-release", "11", "-deprecation", "-feature", "-unchecked", "-Xfatal-warnings") ++
      (CrossVersion.partialVersion(scalaVersion.value) match {
        case Some((2, _)) => Seq("-Xsource:3", "-Xlint:-byname-implicit,_", "-Wunused:imports,privates,locals")
        case _            => Seq("-Wunused:imports,privates,locals")
      }),
    Compile / doc / scalacOptions := Seq("-release", "11"),
    Test / fork := true,
    Test / envVars ++= sys.env.filter { case (k, _) => k.startsWith("COINLORE_") },
    Compile / packageBin / packageOptions +=
      Package.ManifestAttributes("Automatic-Module-Name" -> "com.coinlore.cryptoapi.scaladsl")
  )
