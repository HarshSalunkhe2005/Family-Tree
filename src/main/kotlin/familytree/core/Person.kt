package familytree.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class Gender {
    @SerialName("male") MALE,
    @SerialName("female") FEMALE;

    val other get() = if (this == MALE) FEMALE else MALE
}

/**
 * One person. [parentId] names one parent; that parent's spouse is the other.
 * The field names are the file format, shared with version 1 of the app.
 */
@Serializable
data class Person(
    val id: String,
    val name: String,
    val gender: Gender,
    val place: String = "",
    val phone: String = "",
    val parentId: String? = null,
    val spouseId: String? = null,
    val relationType: String = "independent",
)

/** What the edit form fills in. */
data class Details(val name: String, val gender: Gender, val place: String = "", val phone: String = "")

enum class Relative(val label: String, val gender: Gender) {
    FATHER("Father", Gender.MALE),
    MOTHER("Mother", Gender.FEMALE),
    HUSBAND("Husband", Gender.MALE),
    WIFE("Wife", Gender.FEMALE),
    BROTHER("Brother", Gender.MALE),
    SISTER("Sister", Gender.FEMALE),
    SON("Son", Gender.MALE),
    DAUGHTER("Daughter", Gender.FEMALE),
}

/** A problem with a message written for the person using the app. */
class FamilyError(message: String) : Exception(message)
