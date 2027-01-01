package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studentProfileDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pharmasim_student_profile"
)

class ProfileDataStore(private val context: Context) {

    private val appContext = context.applicationContext

    private object Keys {
        val USER_ID = stringPreferencesKey("user_id")
        val STUDENT_NAME = stringPreferencesKey("student_name")
        val EMAIL = stringPreferencesKey("email")
        val COLLEGE_NAME = stringPreferencesKey("college_name")
        val ROLL_NUMBER = stringPreferencesKey("roll_number")
        val COURSE = stringPreferencesKey("course")
        val YEAR = stringPreferencesKey("year")
        val COMPLETED_PRACTICALS = stringSetPreferencesKey("completed_practicals")
        val SANDBOX_UNLOCKED = booleanPreferencesKey("sandbox_unlocked")
        val PROFILE_SAVED = booleanPreferencesKey("profile_saved")
    }

    fun observeProfile(expectedUid: String): Flow<StudentProfile?> =
        appContext.studentProfileDataStore.data.map { prefs ->
            val saved = prefs[Keys.PROFILE_SAVED] ?: false
            val uid = prefs[Keys.USER_ID].orEmpty()
            if (!saved || uid != expectedUid) {
                null
            } else {
                StudentProfile(
                    userId = uid,
                    studentName = prefs[Keys.STUDENT_NAME].orEmpty(),
                    email = prefs[Keys.EMAIL].orEmpty(),
                    collegeName = prefs[Keys.COLLEGE_NAME].orEmpty(),
                    rollNumber = prefs[Keys.ROLL_NUMBER].orEmpty(),
                    course = prefs[Keys.COURSE] ?: "B.Pharma",
                    year = prefs[Keys.YEAR] ?: "1st Year",
                    completedPracticals = prefs[Keys.COMPLETED_PRACTICALS]?.toList()?.sorted() ?: emptyList(),
                    sandboxUnlocked = prefs[Keys.SANDBOX_UNLOCKED] ?: false
                )
            }
        }

    suspend fun saveProfile(profile: StudentProfile) {
        appContext.studentProfileDataStore.edit { prefs ->
            prefs[Keys.USER_ID] = profile.userId
            prefs[Keys.STUDENT_NAME] = profile.studentName
            prefs[Keys.EMAIL] = profile.email
            prefs[Keys.COLLEGE_NAME] = profile.collegeName
            prefs[Keys.ROLL_NUMBER] = profile.rollNumber
            prefs[Keys.COURSE] = profile.course
            prefs[Keys.YEAR] = profile.year
            prefs[Keys.COMPLETED_PRACTICALS] = profile.completedPracticals.toSet()
            prefs[Keys.SANDBOX_UNLOCKED] = profile.sandboxUnlocked
            prefs[Keys.PROFILE_SAVED] = true
        }
    }

    suspend fun clear() {
        appContext.studentProfileDataStore.edit { it.clear() }
    }
}
