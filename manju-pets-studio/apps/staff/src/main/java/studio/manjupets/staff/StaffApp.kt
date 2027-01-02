package studio.manjupets.staff

import android.app.Application
import android.os.Handler
import android.os.Looper
import com.razorpay.Checkout
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class StaffApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Handler(Looper.getMainLooper()).post {
            Checkout.preload(applicationContext)
        }
    }
}
