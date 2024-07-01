package data.diem.lib

import org.junit.rules.ExternalResource
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import kotlin.reflect.KFunction


const val fgCode = "38;5;"
const val testColor = "\u001b[${fgCode}32m"
const val logColor = "\u001b[${fgCode}123m"
const val announceColor = "\u001b[${fgCode}11m"
const val checkpointColor = "\u001b[${fgCode}218m"
const val resetColor = "\u001b[${fgCode}0m"

fun announce(
    header: String = "TEST",
    test: KFunction<Unit>,
    colorCode: String,
) {
    println("${colorCode}${header.uppercase()} -> ${test.name.lowercase()}$resetColor")
}

fun announce(
    header: String = "TEST",
    test: String,
    colorCode: String,
) {
    println("${colorCode}${header.uppercase()} -> ${test.lowercase()}$resetColor")
}

fun logT(message: String) = println("$logColor > $message $resetColor")

class TestAnnouncer : TestWatcher() {

    private var currentTestName: String? = null

    override fun starting(description: Description?) {
        currentTestName = description?.methodName
        print(testColor.padEnd(50, '<'))
        print(resetColor.padStart(50, '>'))
        print("\n")
        announce("TEST", currentTestName ?: ">> test name unresolved <<", testColor)
    }

    override fun succeeded(description: Description?) {
        super.succeeded(description)
        announce("SUCCESSFUL", currentTestName ?: ">> test name unresolved <<", testColor)

    }

    override fun finished(description: Description?) {
        announce("COMPLETE", currentTestName ?: ">> test name unresolved <<", checkpointColor)
        print(checkpointColor.padEnd(50, '>'))
        print(resetColor.padStart(50, '<'))
        print("\n")
        currentTestName = null
    }

    fun getCurrentTestName() = currentTestName ?: ">> test name unresolved <<"
}

class SetupTeardownWatcher(private val announcer: TestAnnouncer) : ExternalResource() {

    override fun before() {
        announce("SETUP", announcer.getCurrentTestName(), announceColor)
    }

    override fun after() {
        announce("TEARDOWN", announcer.getCurrentTestName(), announceColor)
    }
}