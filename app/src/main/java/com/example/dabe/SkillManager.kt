package com.example.dabe

import android.content.Context
import java.io.File

object SkillManager {

    fun getSkillsDir(context: Context): File {
        val dir = File(context.getExternalFilesDir(null), "skills")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun loadSkills(context: Context): List<String> {
        val dir = getSkillsDir(context)
        val skills = mutableListOf<String>()
        dir.listFiles()?.forEach { file ->
            if (file.isFile) {
                skills.add("Skill Name: ${file.name}\nContent:\n${file.readText()}")
            }
        }
        return skills
    }

    fun saveSkill(context: Context, name: String, content: String): Boolean {
        return try {
            val file = File(getSkillsDir(context), name)
            file.writeText(content)
            true
        } catch (e: Exception) {
            false
        }
    }
}
