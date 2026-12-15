package com.destinationalarm.app.data.remote

import com.destinationalarm.app.domain.model.PlaceSearchResult
import com.destinationalarm.app.domain.model.PlaceSource

/**
 * Built-in major Dhaka bus stops, interchanges, and transit hubs.
 * Ensures search works offline and without a Google Maps API key.
 */
object DhakaOfflineHubs {
    val hubs: List<PlaceSearchResult> =
        listOf(
            hub("uttara_hb", "Uttara House Building", "Sector 3/7, Dhaka-Mymensingh Hwy, Dhaka", 23.8759, 90.3996),
            hub("abdullahpur", "Abdullahpur Bus Stand", "Abdullahpur, Uttara, Dhaka", 23.8797, 90.4008),
            hub("airport", "Hazrat Shahjalal Airport", "Airport Rd, Kurmitola, Dhaka", 23.8434, 90.3978),
            hub("khilkhet", "Khilkhet Bus Stop", "Kuril-Airport Rd, Khilkhet, Dhaka", 23.8312, 90.4201),
            hub("kuril", "Kuril Bishwa Road", "Kuril Flyover, Dhaka", 23.8206, 90.4208),
            hub("banani", "Banani Bus Stand", "Kemal Ataturk Ave, Banani, Dhaka", 23.7937, 90.4066),
            hub("mohakhali", "Mohakhali Bus Terminal", "Bir Uttam AK Khandakar Rd, Mohakhali, Dhaka", 23.7776, 90.4054),
            hub("farmgate", "Farmgate", "Kazi Nazrul Islam Ave, Farmgate, Dhaka", 23.7561, 90.3872),
            hub("karwan_bazar", "Karwan Bazar", "Kazi Nazrul Islam Ave, Karwan Bazar, Dhaka", 23.7516, 90.3941),
            hub("shahbagh", "Shahbagh", "Shahbagh Square, Dhaka", 23.7389, 90.3958),
            hub("gulistan", "Gulistan Bus Stand", "Zero Point / Gulistan, Dhaka", 23.7250, 90.4119),
            hub("motijheel", "Motijheel Shapla Chattar", "Motijheel Commercial Area, Dhaka", 23.7289, 90.4193),
            hub("kamalapur", "Kamalapur Railway Station", "Kamalapur, Motijheel, Dhaka", 23.7317, 90.4264),
            hub("sayedabad", "Sayedabad Bus Terminal", "Sayedabad, Jatrabari, Dhaka", 23.7151, 90.4282),
            hub("jatrabari", "Jatrabari Crossing", "Jatrabari Flyover, Dhaka", 23.7104, 90.4357),
            hub("sadarghat", "Sadarghat Launch Terminal", "Old Dhaka, Sadarghat, Dhaka", 23.7073, 90.4081),
            hub("gabtoli", "Gabtoli Bus Terminal", "Dhaka-Aricha Hwy, Gabtoli, Dhaka", 23.7837, 90.3442),
            hub("technical", "Technical Mor", "Mirpur Rd, Kalyanpur/Technical, Dhaka", 23.7812, 90.3529),
            hub("shyamoli", "Shyamoli Square", "Mirpur Rd, Shyamoli, Dhaka", 23.7746, 90.3654),
            hub("asad_gate", "Asad Gate", "Mirpur Rd, Mohammadpur, Dhaka", 23.7606, 90.3724),
            hub("dhanmondi_27", "Dhanmondi 27", "Mirpur Rd / Satmasjid Rd, Dhanmondi, Dhaka", 23.7549, 90.3755),
            hub("science_lab", "Science Lab", "Mirpur Rd / Elephant Rd, Dhaka", 23.7393, 90.3834),
            hub("mirpur_10", "Mirpur 10 Circle", "Begum Rokeya Ave, Mirpur 10, Dhaka", 23.8069, 90.3687),
            hub("mirpur_1", "Mirpur 1", "Sony Square, Mirpur 1, Dhaka", 23.7956, 90.3537),
            hub("gulshan_1", "Gulshan 1 Circle", "Gulshan Ave, Gulshan 1, Dhaka", 23.7808, 90.4161),
            hub("gulshan_2", "Gulshan 2 Circle", "Gulshan Ave, Gulshan 2, Dhaka", 23.7949, 90.4143),
            hub("rampura", "Rampura Bridge", "Dit Rd, Rampura, Dhaka", 23.7616, 90.4207),
            hub("badda", "Middle Badda", "Progoti Sarani, Badda, Dhaka", 23.7805, 90.4264),
        )

    fun search(query: String): List<PlaceSearchResult> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return hubs.take(6)
        return hubs.filter {
            it.name.lowercase().contains(q) || it.address.lowercase().contains(q)
        }
    }

    private fun hub(
        id: String,
        name: String,
        address: String,
        lat: Double,
        lon: Double,
    ) = PlaceSearchResult(
        id = "offline_$id",
        name = name,
        address = address,
        latitude = lat,
        longitude = lon,
        source = PlaceSource.OFFLINE_DHAKA_PRESET,
    )
}
