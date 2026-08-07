package com.example.sadaqayejariyah.data.repository

import com.example.sadaqayejariyah.core.util.PasswordHasher
import com.example.sadaqayejariyah.core.util.todayEpochDay
import com.example.sadaqayejariyah.data.local.dao.*
import com.example.sadaqayejariyah.data.local.entity.*
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Populates the local database with a demo admin account and starter content the first
 * time the app runs, so every screen has something real to show without a backend.
 */
@Singleton
class SeedDataRepository @Inject constructor(
    private val userDao: UserDao,
    private val zikrDao: ZikrDao,
    private val competitionDao: CompetitionDao,
    private val blogDao: BlogDao,
    private val donationDao: DonationDao,
    private val appConfigDao: AppConfigDao,
) {
    companion object {
        // Local number as typed in the login screen with the default +880 (Bangladesh) country selected.
        const val DEMO_ADMIN_LOCAL_PHONE = "1700000000"
        const val DEMO_ADMIN_PASSWORD = "admin123"
        // Full phone as stored in the DB — must match AuthRepository's dialCode+localNumber convention.
        const val DEMO_ADMIN_FULL_PHONE = "+880$DEMO_ADMIN_LOCAL_PHONE"
    }

    suspend fun seedIfNeeded() {
        seedAdmin()
        seedZikrPresets()
        seedDonation()
        seedBlogs()
        seedCompetition()
        seedAppConfig()
    }

    private suspend fun seedAdmin() {
        if (userDao.findByPhone(DEMO_ADMIN_FULL_PHONE) == null) {
            userDao.insert(
                UserEntity(
                    name = "Admin",
                    phone = DEMO_ADMIN_FULL_PHONE,
                    countryCode = "+880",
                    countryIso = "BD",
                    passwordHash = PasswordHasher.hash(DEMO_ADMIN_PASSWORD),
                    role = "admin",
                )
            )
        }
    }

    private suspend fun seedZikrPresets() {
        if (zikrDao.count() > 0) return
        val presets = listOf(
            ZikrItem(
                titleEn = "Short Darud", titleBn = "সংক্ষিপ্ত দরুদ",
                arabicText = "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ",
                translationEn = "O Allah, send blessings upon Muhammad",
                translationBn = "হে আল্লাহ, মুহাম্মদ (সা.)-এর প্রতি রহমত বর্ষণ করুন",
                dailyTarget = 100, lifetimeTarget = 100000, colorKey = "green", sortOrder = 0
            ),
            ZikrItem(
                titleEn = "Darud Ibrahim", titleBn = "দরুদে ইব্রাহিম",
                arabicText = "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ وَعَلَى آلِ مُحَمَّدٍ",
                translationEn = "O Allah, send blessings upon Muhammad and his family",
                translationBn = "হে আল্লাহ, মুহাম্মদ ও তাঁর পরিবারের প্রতি রহমত বর্ষণ করুন",
                dailyTarget = 100, lifetimeTarget = 100000, colorKey = "gold", sortOrder = 1
            ),
            ZikrItem(
                titleEn = "Istighfar", titleBn = "ইস্তেগফার",
                arabicText = "أَسْتَغْفِرُ اللَّهَ",
                translationEn = "I seek forgiveness from Allah",
                translationBn = "আমি আল্লাহর কাছে ক্ষমা প্রার্থনা করছি",
                dailyTarget = 100, lifetimeTarget = 100000, colorKey = "teal", sortOrder = 2
            ),
            ZikrItem(
                titleEn = "Sayyid al-Istighfar", titleBn = "সাইয়্যিদুল ইস্তেগফার",
                arabicText = "اللَّهُمَّ أَنْتَ رَبِّي لَا إِلَٰهَ إِلَّا أَنْتَ",
                translationEn = "O Allah, You are my Lord, there is no god but You",
                translationBn = "হে আল্লাহ, আপনি আমার প্রভু, আপনি ব্যতীত কোনো উপাস্য নেই",
                dailyTarget = 33, lifetimeTarget = 50000, colorKey = "amber", sortOrder = 3
            ),
            ZikrItem(
                titleEn = "La ilaha illallah", titleBn = "লা ইলাহা ইল্লাল্লাহ",
                arabicText = "لَا إِلَٰهَ إِلَّا اللَّٰهُ",
                translationEn = "There is no god but Allah",
                translationBn = "আল্লাহ ব্যতীত কোনো উপাস্য নেই",
                dailyTarget = 100, lifetimeTarget = 100000, colorKey = "green", sortOrder = 4
            ),
        )
        presets.forEach { zikrDao.insert(it) }
    }

    private suspend fun seedDonation() {
        donationDao.upsertSettings(DonationSettingsEntity())
        if (donationDao.count() > 0) return
        val methods = listOf(
            DonationMethodEntity(name = "bKash", accountOrNumber = "01700-000000", instructionsEn = "Send Money to this number", instructionsBn = "এই নম্বরে সেন্ড মানি করুন", iconKey = "wallet", sortOrder = 0),
            DonationMethodEntity(name = "Nagad", accountOrNumber = "01700-000000", instructionsEn = "Send Money to this number", instructionsBn = "এই নম্বরে সেন্ড মানি করুন", iconKey = "wallet", sortOrder = 1),
            DonationMethodEntity(name = "Rocket", accountOrNumber = "01700-000000-1", instructionsEn = "Send Money to this number", instructionsBn = "এই নম্বরে সেন্ড মানি করুন", iconKey = "wallet", sortOrder = 2),
            DonationMethodEntity(name = "Bank Transfer", accountOrNumber = "Dorud O Istegfar Foundation — A/C 0123456789, Islami Bank BD", instructionsEn = "Use your name as reference", instructionsBn = "রেফারেন্স হিসেবে আপনার নাম ব্যবহার করুন", iconKey = "bank", sortOrder = 3),
        )
        methods.forEach { donationDao.insertMethod(it) }
    }

    private suspend fun seedBlogs() {
        if (blogDao.count() > 0) return
        val posts = listOf(
            BlogPostEntity(
                titleEn = "The Power of Istighfar in Our Daily Lives", titleBn = "আমাদের দৈনন্দিন জীবনে ইস্তেগফারের শক্তি",
                excerptEn = "Istighfar is more than seeking forgiveness; it's a door to countless blessings.",
                excerptBn = "ইস্তেগফার কেবল ক্ষমা প্রার্থনার চেয়েও বেশি কিছু; এটি অসংখ্য বরকতের দরজা।",
                contentEn = "Istighfar is more than seeking forgiveness; it's a door to countless blessings. The more we seek forgiveness from Allah, the more peace, relief, and guidance we find in our hearts and lives.\n\n## What is Istighfar?\nIstighfar means seeking forgiveness from Allah. It is acknowledging our mistakes and turning back to Him with a sincere heart.\n\n## Benefits of Istighfar\n- Erases sins and mistakes.\n- Brings peace to the heart.\n- Opens doors to endless mercy.\n- Helps in times of difficulty.\n\n## How to Make Istighfar a Habit\n1. Make it a part of your daily routine.\n2. Say it with sincerity and understanding.\n3. Repent and make a promise not to return to the sin.\n4. Encourage others and remind your family.\n\n> \"And who can forgive sins except Allah?\" — Quran 3:135\n\nLet's make Istighfar a part of our daily lives and experience the beauty of Allah's forgiveness.",
                contentBn = "ইস্তেগফার কেবল ক্ষমা প্রার্থনার চেয়েও বেশি কিছু; এটি অসংখ্য বরকতের দরজা। আমরা যত বেশি আল্লাহর কাছে ক্ষমা প্রার্থনা করি, তত বেশি শান্তি, স্বস্তি ও পথনির্দেশনা আমাদের হৃদয়ে ও জীবনে খুঁজে পাই।",
                category = "quran_hadith", author = "Ahmad Ali", readTimeMinutes = 5,
            ),
            BlogPostEntity(
                titleEn = "Building a Strong Connection with Allah", titleBn = "আল্লাহর সাথে দৃঢ় সম্পর্ক গড়ে তোলা",
                excerptEn = "A strong connection with Allah brings peace to the heart and purpose to our lives.",
                excerptBn = "আল্লাহর সাথে দৃঢ় সম্পর্ক হৃদয়ে শান্তি ও জীবনে উদ্দেশ্য নিয়ে আসে।",
                contentEn = "A strong connection with Allah brings peace to the heart and purpose to our lives. Regular prayer, dhikr and reflection on the Quran are the foundation of this bond.",
                contentBn = "আল্লাহর সাথে দৃঢ় সম্পর্ক হৃদয়ে শান্তি ও জীবনে উদ্দেশ্য নিয়ে আসে।",
                category = "faith", author = "Ahmad Ali", readTimeMinutes = 6,
            ),
            BlogPostEntity(
                titleEn = "Gratitude: The Secret to Inner Peace", titleBn = "কৃতজ্ঞতা: অন্তরের শান্তির রহস্য",
                excerptEn = "Gratitude shifts our focus from what we lack to the countless blessings we have.",
                excerptBn = "কৃতজ্ঞতা আমাদের দৃষ্টিকে অভাব থেকে আমাদের অসংখ্য নিয়ামতের দিকে সরিয়ে দেয়।",
                contentEn = "Gratitude shifts our focus from what we lack to the countless blessings we have.",
                contentBn = "কৃতজ্ঞতা আমাদের দৃষ্টিকে অভাব থেকে আমাদের অসংখ্য নিয়ামতের দিকে সরিয়ে দেয়।",
                category = "lifestyle", author = "Ahmad Ali", readTimeMinutes = 4,
            ),
            BlogPostEntity(
                titleEn = "A Story of Patience and Trust in Allah", titleBn = "ধৈর্য ও আল্লাহর প্রতি আস্থার একটি গল্প",
                excerptEn = "Sometimes the tests we face are the very reason for the blessings we receive.",
                excerptBn = "কখনো কখনো আমরা যে পরীক্ষার সম্মুখীন হই তা-ই আমাদের প্রাপ্ত নিয়ামতের কারণ।",
                contentEn = "Sometimes the tests we face are the very reason for the blessings we receive.",
                contentBn = "কখনো কখনো আমরা যে পরীক্ষার সম্মুখীন হই তা-ই আমাদের প্রাপ্ত নিয়ামতের কারণ।",
                category = "stories", author = "Ahmad Ali", readTimeMinutes = 7,
            ),
        )
        posts.forEach { blogDao.insert(it) }
    }

    private suspend fun seedCompetition() {
        val today = todayEpochDay()
        competitionDao.insert(
            CompetitionEntity(
                titleEn = "1000 Salawat Challenge", titleBn = "১০০০ সালাওয়াত চ্যালেঞ্জ",
                shortDescEn = "Spread blessings, earn rewards", shortDescBn = "বরকত অর্জন করুন, পুরস্কার জিতুন",
                descriptionEn = "This is a daily zikr competition. Increase your zikr and earn rewards from Allah.\n\nTry to do more zikr every day and be consistent.\n\nYou can submit your zikr count once per day.",
                descriptionBn = "এটি একটি দৈনিক জিকির প্রতিযোগিতা। আপনার জিকির বাড়ান এবং আল্লাহর কাছ থেকে পুরস্কার অর্জন করুন।",
                startDateEpochDay = today - 7,
                endDateEpochDay = today + 23,
                dailySubmissionLimit = "once",
                status = "active",
                collectiveTarget = 500000,
            )
        )
    }

    private suspend fun seedAppConfig() {
        if (appConfigDao.get() == null) {
            appConfigDao.upsert(AppConfigEntity(minSupportedVersionCode = 1, latestVersionCode = 1))
        }
    }
}
