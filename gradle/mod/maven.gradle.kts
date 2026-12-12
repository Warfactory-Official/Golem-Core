// Every publication -> <mod.version>-SNAPSHOT on repo.warfactory.co/snapshots (`publish`). Credentials: -PwarfactoryUser /
// -PwarfactoryToken or WARFACTORY_MAVEN_USER / WARFACTORY_MAVEN_TOKEN.
apply(plugin = "maven-publish")

configure<PublishingExtension> {
    publications.withType<MavenPublication>().configureEach {
        version = "${property("mod.version")}-SNAPSHOT"
    }
    repositories {
        maven {
            name = "WarfactorySnapshots"
            url = uri("https://repo.warfactory.co/snapshots")
            credentials {
                username = (findProperty("warfactoryUser") ?: System.getenv("WARFACTORY_MAVEN_USER"))?.toString()
                password = (findProperty("warfactoryToken") ?: System.getenv("WARFACTORY_MAVEN_TOKEN"))?.toString()
            }
        }
    }
}
