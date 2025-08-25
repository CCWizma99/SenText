package com.example.sentext

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.*
import androidx.activity.compose.setContent
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf



class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                SenTextScreen()
            }
        }
    }
}

@Composable
fun SenTextScreen() {
    val context = LocalContext.current

    var textContent by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf("untitled.txt") }
    var currentFileUri by remember { mutableStateOf<Uri?>(null) }

    // Undo/Redo History
    var textHistory by remember { mutableStateOf(listOf("")) }
    var historyIndex by remember { mutableStateOf(0) }

    fun updateTextHistory(newText: String) {
        if (newText != textContent) {
            val newHistory = textHistory.take(historyIndex + 1) + newText
            textHistory = newHistory
            historyIndex = newHistory.size - 1
            textContent = newText
        }
    }

    fun undo() {
        if (historyIndex > 0) {
            historyIndex--
            textContent = textHistory[historyIndex]
        }
    }

    fun redo() {
        if (historyIndex < textHistory.size - 1) {
            historyIndex++
            textContent = textHistory[historyIndex]
        }
    }

    // --- File Handling ---
    fun newFile() {
        textContent = ""
        fileName = "untitled.txt"
        currentFileUri = null
        textHistory = listOf("")
        historyIndex = 0
        Toast.makeText(context, "New file started", Toast.LENGTH_SHORT).show()
    }

    // Suggest file name based on content
    fun suggestFileName(content: String): String {
        return when {
            content.contains("fun ") || content.contains("val ") -> "untitled.kt"
            content.contains("class ") && content.contains("public static void main") -> "untitled.java"
            content.contains("#include") && content.contains("int main(") -> "untitled.c"
            content.contains("#include") && content.contains("std::") -> "untitled.cpp"
            content.contains("def ") || content.contains("import ") -> "untitled.py"
            else -> "untitled.txt"
        }
    }

    // Helpers for reading/writing
    fun readTextFromUri(uri: Uri): String {
        context.contentResolver.openInputStream(uri).use { input ->
            BufferedReader(InputStreamReader(input!!)).use { br ->
                return br.readText()
            }
        }
    }

    fun writeToFile(uri: Uri, text: String) {
        context.contentResolver.openOutputStream(uri, "wt").use { out ->
            BufferedWriter(OutputStreamWriter(out!!)).use { writer ->
                writer.write(text)
            }
        }
    }

    fun queryDisplayName(uri: Uri): String? {
        var name: String? = null
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) {
                    name = it.getString(index)
                }
            }
        }
        return name
    }

    // --- Launchers ---
    val openDocument = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            currentFileUri = uri
            fileName = queryDisplayName(uri) ?: "untitled.txt"
            val content = readTextFromUri(uri)
            textContent = content
            textHistory = listOf(content)
            historyIndex = 0
        }
    }

    val createDocument = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        uri?.let {
            currentFileUri = uri
            fileName = queryDisplayName(uri) ?: "untitled.txt"
            writeToFile(uri, textContent)
            Toast.makeText(context, "Saved $fileName", Toast.LENGTH_SHORT).show()
        }
    }

    fun saveFile() {
        if (currentFileUri == null) {
            val suggestedName = suggestFileName(textContent)
            createDocument.launch(suggestedName)
        } else {
            writeToFile(currentFileUri!!, textContent)
            Toast.makeText(context, "Saved $fileName", Toast.LENGTH_SHORT).show()
        }
    }

    // --- UI ---
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF6366F1))
    ) {
        // Header
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = "SenText",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = fileName, fontSize = 14.sp, color = Color.Black.copy(alpha = 0.7f))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { newFile() }) { Text("+", fontSize = 18.sp) }
                    TextButton(onClick = { openDocument.launch(arrayOf("text/*", "application/java", "application/python")) }) {
                        Text("📁", fontSize = 18.sp)
                    }
                    TextButton(onClick = { undo() }) { Text("↶", fontSize = 18.sp) }
                    TextButton(onClick = { redo() }) { Text("↷", fontSize = 18.sp) }
                }
            }
        }

        // Editor
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color.Black, shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .padding(16.dp)
        ) {
            TextField(
                value = textContent,
                onValueChange = { updateTextHistory(it) },
                modifier = Modifier.fillMaxSize(),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White.copy(alpha = 0.7f),
                    cursorColor = Color.White,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, color = Color.White)
            )
        }

        // Bottom Buttons
        Row(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF6366F1)).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Button(
                onClick = { saveFile() },
                modifier = Modifier.weight(1f).height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Black),
                shape = RoundedCornerShape(24.dp)
            ) {
                Text("Save", color = Color.White, fontSize = 16.sp)
            }

            Button(
                onClick = { /* Compile action */ },
                modifier = Modifier.weight(1f).height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Black),
                shape = RoundedCornerShape(24.dp)
            ) {
                Text("Compile", color = Color.White, fontSize = 16.sp)
            }
        }
    }
}
