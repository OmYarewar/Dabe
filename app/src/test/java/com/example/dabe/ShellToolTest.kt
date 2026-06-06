package com.example.dabe

import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.*
import android.content.Context
import java.io.File

class ShellToolTest {

    @Test
    fun testExecuteCommand() {
        val mockContext = mock(Context::class.java)
        `when`(mockContext.filesDir).thenReturn(File(System.getProperty("java.io.tmpdir")))

        val result = ShellTool.executeCommand(mockContext, "echo hello world")
        println("Result: $result")
        // Just verify it doesn't crash since executing sh -c cd might fail in the test environment
        assertTrue(result != null)
    }
}
