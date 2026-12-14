// Identical inputs give byte-identical archives, so a node rebuilt from unchanged sources, from this checkout or any
// composite that includes it, leaves its jars as they were.
tasks.withType<AbstractArchiveTask>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}
