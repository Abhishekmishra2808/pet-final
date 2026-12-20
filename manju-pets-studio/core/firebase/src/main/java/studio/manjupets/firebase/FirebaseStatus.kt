package studio.manjupets.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseStatus @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun isConfigured(): Boolean = FirebaseApp.getApps(context).isNotEmpty()
}
