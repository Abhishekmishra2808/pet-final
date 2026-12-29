package studio.manjupets.customer.ui

import androidx.annotation.DrawableRes
import studio.manjupets.customer.R
import studio.manjupets.model.ServiceCategory

@DrawableRes
fun petImageFor(label: String): Int {
    val name = label.lowercase()
    return when {
        "cat" in name -> R.drawable.img_cat
        "walk" in name -> R.drawable.img_walk
        "board" in name -> R.drawable.img_boarding
        "train" in name || "obedience" in name -> R.drawable.img_training
        "spa" in name || "well" in name || "bath" in name || "shampoo" in name -> R.drawable.img_spa
        "groom" in name || "haircut" in name || "styling" in name -> R.drawable.img_grooming
        else -> R.drawable.img_dog
    }
}

fun categoryGroup(category: ServiceCategory): String {
    val name = category.name.lowercase()
    return when {
        "board" in name -> "Stay & Care"
        "train" in name -> "Wellness"
        "walk" in name -> "Wellness"
        "spa" in name || "well" in name -> "Wellness"
        "groom" in name || "cat" in name -> "Wellness"
        else -> "Studio services"
    }
}

data class PromoSlide(
    val title: String,
    val image: Int,
    val action: String = "Book Now",
)
