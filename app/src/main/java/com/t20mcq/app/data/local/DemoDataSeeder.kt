package com.t20mcq.app.data.local

import com.t20mcq.app.data.local.dao.T20Dao
import com.t20mcq.app.data.local.entity.*
import com.t20mcq.app.data.remote.dto.*

/**
 * Seeds realistic T20MCQ Bengali/English sample content into Room SQLite
 * so you can immediately install & test every feature (including full offline mode)
 * BEFORE uploading mobile-api/ to cPanel.
 *
 * The moment mobile-api/ is live on t20mcq.com, the app automatically replaces
 * demo records with your 100% real MySQL database content.
 */
object DemoDataSeeder {

    val demoUser = UserDto(
        id = 999,
        name = "Demo Student (T20MCQ)",
        email = "01711000000",
        role = "user",
        activeCourses = listOf(
            ActiveCourseDto(
                id = 1,
                title = "DU & NU Admission Complete Batch",
                subtitle = "Full Live Exam + 33,000+ MCQ + Notes",
                slug = "du-nu-admission-batch",
                expiresAt = "2027-06-30"
            )
        ),
        unlockedCategoryIds = listOf(1, 2, 3)
    )

    val demoTodayLiveExams = listOf(
        LiveExamDto(
            id = 501,
            topic = "সাধারণ জ্ঞান - 26 (সাম্প্রতিক সাধারণ জ্ঞান)",
            slug = "demo-gk-26",
            description = "বাংলাদেশ ও আন্তর্জাতিক সাম্প্রতিক বিষয়াবলি",
            marks = 20,
            passingMarks = 12,
            negativeMarks = 25,
            duration = 10,
            liveAt = "Today",
            subjectId = 5,
            subjectName = "বিভাগভিত্তিক বিষয় (Demo Live)",
            questionsCount = 5,
            attendeeCount = 418,
            isLocked = false,
            hasAttempted = false
        ),
        LiveExamDto(
            id = 502,
            topic = "Weekly Revision Exam 50 Mark-7 (Business)",
            slug = "demo-weekly-business",
            description = "হিসাববিজ্ঞান, ব্যবস্থাপনা ও ইংরেজি রিভিশন",
            marks = 50,
            passingMarks = 30,
            negativeMarks = 25,
            duration = 20,
            liveAt = "Today",
            subjectId = 6,
            subjectName = "আবশ্যিক বিষয়সমূহ (Paid Preview)",
            questionsCount = 50,
            attendeeCount = 312,
            isLocked = true,
            hasAttempted = false
        ),
        LiveExamDto(
            id = 503,
            topic = "Weekly Revision Exam 50 Mark-7 (মানবিক)",
            slug = "demo-weekly-arts",
            description = "বাংলা, ইংরেজি ও সাধারণ জ্ঞান চূড়ান্ত প্রস্তুতি",
            marks = 50,
            passingMarks = 30,
            negativeMarks = 25,
            duration = 20,
            liveAt = "Today",
            subjectId = 1,
            subjectName = "মানবিক বিভাগ (Demo Live)",
            questionsCount = 5,
            attendeeCount = 524,
            isLocked = false,
            hasAttempted = false
        )
    )

    val demoTopScorers = TopScorersGroupDto(
        daily = listOf(
            ScorerDto(1, 101, "Samira Sanom", null, 45.75, 3),
            ScorerDto(2, 102, "Martin Luther Fernandez", null, 35.00, 2),
            ScorerDto(3, 103, "Samia Akter", null, 25.75, 2)
        ),
        weekly = listOf(
            ScorerDto(1, 104, "Tanvir Ahmed", null, 182.50, 8),
            ScorerDto(2, 101, "Samira Sanom", null, 174.25, 7),
            ScorerDto(3, 105, "Nusrat Jahan", null, 165.00, 7)
        ),
        monthly = listOf(
            ScorerDto(1, 101, "Samira Sanom", null, 612.75, 24),
            ScorerDto(2, 104, "Tanvir Ahmed", null, 598.00, 23),
            ScorerDto(3, 106, "Rakibul Islam", null, 571.50, 22)
        )
    )

    val demoCourses = listOf(
        CourseDto(
            id = 1,
            title = "HSC & University Admission Complete Bundle",
            subtitle = "৩০,০০০+ ব্যাখ্যাসহ MCQ, ২০০+ লাইভ এক্সাম ও স্পেশাল নোটস",
            slug = "admission-complete-bundle",
            thumbnail = null,
            coverImage = null,
            feature1 = "৩০,০০০+ ব্যাখ্যাসহ MCQ ও প্রশ্নব্যাংক",
            feature2 = "প্রতিদিন রিয়েল-টাইম লাইভ এক্সাম ও মেরিট লিস্ট",
            feature3 = "অধ্যায়ভিত্তিক নোটস ও ফুল অফলাইন অ্যাক্সেস",
            classes = "100+ Video Classes",
            sheets = "196+ Study Notes",
            exams = "259+ Live Exams",
            price = 1500.0,
            salePrice = 699.0,
            validity = 365,
            isEnrolled = false,
            purchaseUrl = "https://t20mcq.com/course"
        ),
        CourseDto(
            id = 2,
            title = "NU Business & Humanities Admission Special",
            subtitle = "জাতীয় বিশ্ববিদ্যালয় ভর্তি পরীক্ষার বিগত ১৫ বছরের প্রশ্নব্যাংক ও মডেল টেস্ট",
            slug = "nu-admission-special",
            thumbnail = null,
            coverImage = null,
            feature1 = "বিগত ১৫ বছরের NU প্রশ্নব্যাংক সমাধান",
            feature2 = "সাপ্তাহিক রিভিশন লাইভ এক্সাম",
            feature3 = "নেগেটিভ মার্কিং প্র্যাকটিস ও এনালাইসিস",
            classes = "60+ Classes",
            sheets = "90+ Sheets",
            exams = "120+ Exams",
            price = 999.0,
            salePrice = 499.0,
            validity = 180,
            isEnrolled = false,
            purchaseUrl = "https://t20mcq.com/course"
        )
    )

    val demoVideos = listOf(
        VideoDto(1, "HSC ICT Chapter 3: Number System Shortcut Class", "ict-number-system", null, "https://t20mcq.com/video", "বাইনারি, অক্টাল ও হেক্সাডেসিমেল রূপান্তরের সহজ টেকনিক।", 4, "ICT"),
        VideoDto(2, "English Admission Grammar: Right Form of Verbs", "english-right-form-verbs", null, "https://t20mcq.com/video", "ভর্তি পরীক্ষায় বারবার আসা ২০টি গুরুত্বপূর্ণ রুলস।", 3, "English"),
        VideoDto(3, "বাংলা ব্যাকরণ: সমাস চেনার সুপার শর্টকাট", "bangla-shomash", null, "https://t20mcq.com/video", "মাত্র ১৫ মিনিটে দ্বন্দ্ব, কর্মধারয় ও বহুব্রীহি সমাস আয়ত্ত করুন।", 2, "ব্যাকরণ")
    )

    val demoLiveExamQuestions = listOf(
        QuestionDto(5001, question = "বাংলাদেশের বর্তমান সাংবিধানিক নাম কী?", answer1 = "বাংলাদেশ প্রজাতন্ত্র", answer2 = "গণপ্রজাতন্ত্রী বাংলাদেশ", answer3 = "জনগণের বাংলাদেশ", answer4 = "স্বাধীন বাংলাদেশ", correctAnswer = "2", explanation = "সংবিধানের ১ম অনুচ্ছেদ অনুযায়ী বাংলাদেশের সাংবিধানিক নাম 'গণপ্রজাতন্ত্রী বাংলাদেশ'।"),
        QuestionDto(5002, question = "বাইনারি সংখ্যা (1010)₂ এর ডেসিমেল মান কত?", answer1 = "8", answer2 = "10", answer3 = "12", answer4 = "14", correctAnswer = "2", explanation = "1×2³ + 0×2² + 1×2¹ + 0×2⁰ = 8 + 0 + 2 + 0 = 10।"),
        QuestionDto(5003, question = "Choose the correct passive form of: 'Who broke the glass?'", answer1 = "By whom was the glass broken?", answer2 = "Who was broken the glass?", answer3 = "By whom the glass was broken?", answer4 = "Whom was the glass broken by?", correctAnswer = "1", explanation = "'Who' যুক্ত Past Indefinite Tense এর Passive voice হয় 'By whom + was/were + object + V3?'।"),
        QuestionDto(5004, question = "'অপরিচিতা' গল্পের কথকের নাম কী?", answer1 = "শম্ভুনাথ", answer2 = "অনুপম", answer3 = "হরিশ", answer4 = "বিনুদা", correctAnswer = "2", explanation = "রবীন্দ্রনাথ ঠাকুরের 'অপরিচিতা' গল্পটি উত্তম পুরুষে অনুপমের জবানিতে রচিত।"),
        QuestionDto(5005, question = "HTML-এ হাইপারলিঙ্ক তৈরির জন্য কোন ট্যাগ ব্যবহৃত হয়?", answer1 = "<link>", answer2 = "<href>", answer3 = "<a>", answer4 = "<url>", correctAnswer = "3", explanation = "HTML-এ হাইপারলিঙ্ক তৈরি করতে anchor tag <a> এবং href অ্যাট্রিবিউট ব্যবহার করা হয়।")
    )

    suspend fun seedIfEmpty(dao: T20Dao) {
        if (dao.getCategoryCount() > 0) return

        dao.insertCategories(
            listOf(
                CategoryEntity(1, "আবশ্যিক বিষয়সমূহ", "common-subjects", null, "বাংলা, ইংরেজি ও ICT", true, true, true, true, true, true, null),
                CategoryEntity(2, "মানবিক বিভাগ", "humanities", null, "ইতিহাস, পৌরনীতি, অর্থনীতি ও সাধারণ জ্ঞান", true, true, true, true, true, true, null),
                CategoryEntity(3, "বাণিজ্য বিভাগ", "business-studies", null, "হিসাববিজ্ঞান, ব্যবস্থাপনা ও ফিন্যান্স", true, true, true, true, true, true, null),
                CategoryEntity(4, "ব্যবসায় শিক্ষা NU", "business-nu", null, "জাতীয় বিশ্ববিদ্যালয় বিগত বছরের প্রশ্ন", false, false, false, true, false, false, null),
                CategoryEntity(5, "মানবিক NU", "humanities-nu", null, "জাতীয় বিশ্ববিদ্যালয় মানবিক প্রশ্নব্যাংক", false, false, false, true, false, false, null)
            )
        )

        dao.insertSubjects(
            listOf(
                SubjectEntity(1, "বাংলা ১ম পত্র", "bangla-1st", null, "গদ্য ও পদ্য", true, true, true, true, true, true, null),
                SubjectEntity(2, "ব্যাকরণ", "bangla-grammar", null, "বাংলা ২য় পত্র ব্যাকরণ", true, true, true, true, true, true, null),
                SubjectEntity(3, "English", "english", null, "Grammar & Vocabulary", true, true, true, true, true, true, null),
                SubjectEntity(4, "ICT", "ict", null, "তথ্য ও যোগাযোগ প্রযুক্তি", true, true, true, true, true, true, null),
                SubjectEntity(5, "সাধারণ জ্ঞান", "general-knowledge", null, "বাংলাদেশ ও আন্তর্জাতিক", true, true, true, true, true, true, null),
                SubjectEntity(6, "হিসাববিজ্ঞান", "accounting", null, "Accounting 1st & 2nd Paper", true, true, true, true, true, true, null)
            )
        )

        dao.insertCategorySubjects(
            listOf(
                CategorySubjectEntity(1, 1),
                CategorySubjectEntity(1, 2),
                CategorySubjectEntity(1, 3),
                CategorySubjectEntity(1, 4),
                CategorySubjectEntity(2, 5),
                CategorySubjectEntity(2, 1),
                CategorySubjectEntity(3, 6),
                CategorySubjectEntity(3, 3)
            )
        )

        dao.insertChapters(
            listOf(
                ChapterEntity(1, 4, "অধ্যায় ১: বিশ্ব ও বাংলাদেশ প্রেক্ষিত", "ict-ch-1", "ভার্চুয়াল রিয়েলিটি, ক্রায়োসার্জারি ও বায়োমেট্রিক্স", true, true, 5, 2, isLocked = false, isSynced = true),
                ChapterEntity(2, 4, "অধ্যায় ৩: সংখ্যা পদ্ধতি ও ডিজিটাল ডিভাইস", "ict-ch-3", "বাইনারি, লজিক গেট ও অ্যাডার", true, true, 5, 2, isLocked = false, isSynced = true),
                ChapterEntity(3, 4, "অধ্যায় ৪: ওয়েব ডিজাইন ও HTML (Paid)", "ict-ch-4", "HTML ট্যাগ, টেবিল ও হাইপারলিঙ্ক", true, true, 4, 1, isLocked = true, isSynced = false),
                ChapterEntity(4, 1, "অপরিচিতা — রবীন্দ্রনাথ ঠাকুর", "oporichita", "গুরুত্বপূর্ণ বোর্ড ও ভর্তি MCQ", true, true, 4, 1, isLocked = false, isSynced = true),
                ChapterEntity(5, 2, "সমাস ও সন্ধি", "shomash-shondhi", "বারবার আসা ব্যাকরণ প্রশ্ন", true, true, 4, 1, isLocked = false, isSynced = true),
                ChapterEntity(6, 3, "Right Form of Verbs & Preposition", "english-verbs", "University Admission High-Frequency", true, true, 4, 1, isLocked = false, isSynced = true),
                ChapterEntity(7, 5, "বাংলাদেশ বিষয়াবলি ও মুক্তিযুদ্ধ", "gk-bd", "গুরুত্বপূর্ণ সাধারণ জ্ঞান", true, true, 4, 1, isLocked = false, isSynced = true),
                ChapterEntity(8, 6, "হিসাববিজ্ঞান পরিচিতি ও জাবেদা", "acc-journal", "মৌলিক নীতিমালা ও লেনদেন", true, true, 4, 1, isLocked = false, isSynced = true)
            )
        )

        dao.insertMcqQuestions(
            listOf(
                // ICT Ch 1
                McqQuestionEntity(101, 1, "নিচের কোনটি বায়োমেট্রিক্স পদ্ধতিতে আচরণগত বৈশিষ্ট্য হিসেবে ব্যবহৃত হয়?", "ফিঙ্গারপ্রিন্ট", "আইরিশ স্ক্যান", "ভয়েস রিকগনিশন", "ফেস রিকগনিশন", "3", "ভয়েস রিকগনিশন, টাইপিং কী-স্ট্রোক ও সিগনেচার হলো আচরণগত (Behavioral) বায়োমেট্রিক্স।", null, null),
                McqQuestionEntity(102, 1, "ক্রায়োসার্জারিতে সাধারণত কোন গ্যাসটি বেশি ব্যবহৃত হয়?", "অক্সিজেন", "তরল নাইট্রোজেন", "কার্বন ডাই অক্সাইড", "হাইড্রোজেন", "2", "ক্রায়োসার্জারিতে অত্যধিক শীতল তাপমাত্রা (-196°C) তৈরিতে তরল নাইট্রোজেন ব্যবহৃত হয়।", null, null),
                McqQuestionEntity(103, 1, "ভার্চুয়াল রিয়েলিটিতে কোন ধরনের ইমেজ ব্যবহৃত হয়?", "একমাত্রিক", "দ্বিমাত্রিক", "ত্রিমাত্রিক (3D)", "চতুর্মাত্রিক", "3", "ভার্চুয়াল রিয়েলিটি কম্পিউটার নিয়ন্ত্রিত ত্রিমাত্রিক (3D) কাল্পনিক পরিবেশ সৃষ্টি করে।", null, null),
                McqQuestionEntity(104, 1, "ন্যানোটেকনোলজিতে ১ ন্যানোমিটার সমান কত মিটার?", "10⁻⁶ মিটার", "10⁻⁹ মিটার", "10⁻¹² মিটার", "10⁻³ মিটার", "2", "১ ন্যানোমিটার = 10⁻⁹ মিটার (এক মিটারের একশো কোটি ভাগের এক ভাগ)।", null, null),
                McqQuestionEntity(105, 1, "বিশ্বগ্রাম (Global Village) ধারণার প্রবক্তা কে?", "টিম বার্নার্স লি", "মার্শাল ম্যাকলুহান", "চার্লস ব্যাবেজ", "বিল গেটস", "2", "কানাডীয় দার্শনিক মার্শাল ম্যাকলুহান ১৯৬২ সালে সর্বপ্রথম Global Village ধারণা দেন।", null, null),

                // ICT Ch 3
                McqQuestionEntity(106, 2, "হেক্সাডেসিমেল সংখ্যা পদ্ধতির ভিত্তি (Base) কত?", "2", "8", "10", "16", "4", "হেক্সাডেসিমেলে 0–9 এবং A–F মোট ১৬টি অঙ্ক থাকায় এর ভিত্তি ১৬।", null, null),
                McqQuestionEntity(107, 2, "(1101)₂ এর দশমিক (Decimal) মান কত?", "11", "12", "13", "15", "3", "1×8 + 1×4 + 0×2 + 1×1 = 8 + 4 + 0 + 1 = 13।", null, null),
                McqQuestionEntity(108, 2, "নিচের কোন গেটটি সার্বজনীন (Universal) গেট?", "AND", "OR", "NAND", "XOR", "3", "NAND এবং NOR গেটকে সার্বজনীন গেট বলা হয়, কারণ এগুলো দিয়ে যেকোনো লজিক গেট তৈরি করা যায়।", null, null),
                McqQuestionEntity(109, 2, "বুলিয়ান অ্যালজেব্রায় A + Ā এর মান কত?", "0", "1", "A", "Ā", "2", "পূরক উপপাদ্য অনুযায়ী যেকোনো চলক ও তার পূরকের যোগফল সর্বদা 1 হয় (A + Ā = 1)।", null, null),
                McqQuestionEntity(110, 2, "ইউনিকোড (Unicode) কত বিটের কোড?", "7 বিট", "8 বিট", "16 বিট", "4 বিট", "3", "ইউনিকোড মূলত ১৬ বিটের কোড (২¹⁶ = ৬৫,৫৩৬টি অদ্বিতীয় চিহ্ন ধারণ করতে পারে)।", null, null),

                // Bangla 1st
                McqQuestionEntity(111, 4, "'অপরিচিতা' গল্পে কল্যাণীর পিতার নাম কী?", "হরিশ", "শম্ভুনাথ সেন", "বিনুদা", "মামা", "2", "কল্যাণীর পিতা শম্ভুনাথ সেন ছিলেন অত্যন্ত ব্যক্তিত্বসম্পন্ন মানুষ।", null, null),
                McqQuestionEntity(112, 4, "'অপরিচিতা' গল্পটি প্রথম কোন পত্রিকায় প্রকাশিত হয়?", "সবুজপত্র", "বঙ্গদর্শন", "ভারতী", "কল্লোল", "1", "১৯১৪ সালে প্রমথ চৌধুরী সম্পাদিত 'সবুজপত্র' পত্রিকায় গল্পটি প্রথম প্রকাশিত হয়।", null, null),
                McqQuestionEntity(113, 4, "অনুপমের বয়স গল্পের শুরুতে কত ছিল?", "২৩ বছর", "২৫ বছর", "২৭ বছর", "২৯ বছর", "3", "গল্পের শুরুতেই অনুপম বলেছে—'আজ আমার বয়স সাতাশ মাত্র'।", null, null),
                McqQuestionEntity(114, 4, "'ফল্গু' কী?", "একটি ফুল", "অন্তঃসলিলা নদী", "একটি পর্বত", "একটি ঋতু", "2", "ফল্গু ভারতের বিহার রাজ্যের একটি অন্তঃসলিলা নদী যার ওপরে বালি কিন্তু নিচে জলধারা।", null, null),

                // Bangla Grammar
                McqQuestionEntity(115, 5, "'নীল যে পদ্ম = নীলপদ্ম' — এটি কোন সমাস?", "দ্বন্দ্ব সমাস", "কর্মধারয় সমাস", "বহুব্রীহি সমাস", "তৎপুরুষ সমাস", "2", "বিশেষণ ও বিশেষ্য পদের সমাসে পরপদের অর্থ প্রাধান্য পেলে কর্মধারয় সমাস হয়।", null, null),
                McqQuestionEntity(116, 5, "'বিদ্যালয়' শব্দের সঠিক সন্ধি বিচ্ছেদ কোনটি?", "বিদ্য + আলয়", "বিদ্যা + আলয়", "বিদ্ + আলয়", "বিদ্যা + লয়", "2", "আ + আ = আ; তাই বিদ্যা + আলয় = বিদ্যালয়।", null, null),
                McqQuestionEntity(117, 5, "'আশীবিষ' কোন সমাসের উদাহরণ?", "বহুব্রীহি", "দ্বিগু", "অব্যয়ীভাব", "কর্মধারয়", "1", "আশীতে (দাঁতে) বিষ যার = আশীবিষ (সাপ), এখানে অন্য পদ প্রাধান্য পেয়েছে, তাই বহুব্রীহি।", null, null),
                McqQuestionEntity(118, 5, "'নাবিক' শব্দের সন্ধি বিচ্ছেদ কোনটি?", "নৌ + ইক", "না + বিক", "নো + ইক", "নব + ইক", "1", "ঔ + ই = আবি; তাই নৌ + ইক = নাবিক।", null, null),

                // English
                McqQuestionEntity(119, 6, "It is high time we ___ our bad habits.", "change", "changed", "have changed", "will change", "2", "'It is high time + subject' এর পর সবসময় Verb-এর Past form (V2) বসে।", null, null),
                McqQuestionEntity(120, 6, "He is good ___ Mathematics.", "in", "at", "on", "for", "2", "দক্ষতা বোঝাতে 'good' এর পর appropriate preposition 'at' বসে।", null, null),
                McqQuestionEntity(121, 6, "Had I seen him, I ___ him the news.", "would tell", "will tell", "would have told", "told", "3", "3rd Conditional: Had + S + V3 ..., S + would have + V3 বসে।", null, null),
                McqQuestionEntity(122, 6, "The antonym of 'Benevolent' is ___.", "Kind", "Generous", "Malevolent", "Helpful", "3", "Benevolent অর্থ পরোপকারী; এর বিপরীত শব্দ Malevolent (অনিষ্টকারী)।", null, null),

                // GK
                McqQuestionEntity(123, 7, "বাংলাদেশের মুক্তিযুদ্ধে মোট কয়টি সেক্টর ছিল?", "৭টি", "৯টি", "১১টি", "১৪টি", "3", "১৯৭১ সালের মুক্তিযুদ্ধে সমগ্র বাংলাদেশকে ১১টি সেক্টরে ভাগ করা হয়েছিল।", null, null),
                McqQuestionEntity(124, 7, "বাংলাদেশের জাতীয় সংসদের আসন সংখ্যা মোট কতটি?", "৩০০টি", "৩৩০টি", "৩৫০টি", "৩৪৫টি", "3", "সরাসরি নির্বাচিত ৩০০টি এবং সংরক্ষিত নারী আসন ৫০টি সহ মোট ৩৫০টি আসন।", null, null),
                McqQuestionEntity(125, 7, "জাতিসংঘের সদর দপ্তর কোথায় অবস্থিত?", "জেনেভা", "নিউইয়র্ক", "প্যারিস", "লন্ডন", "2", "জাতিসংঘের সদর দপ্তর যুক্তরাষ্ট্রের নিউইয়র্ক শহরে অবস্থিত।", null, null),
                McqQuestionEntity(126, 7, "বাংলাদেশের দীর্ঘতম নদী কোনটি?", "পদ্মা", "মেঘনা", "যমুনা", "সুরমা", "2", "বাংলাদেশের দীর্ঘতম ও প্রশস্ততম নদী মেঘনা (সুরমা-মেঘনা নদী ব্যবস্থা)।", null, null),

                // Accounting
                McqQuestionEntity(127, 8, "হিসাব সমীকরণ (Accounting Equation) কোনটি?", "A = L + E", "A = L - E", "L = A + E", "E = A + L", "1", "মৌলিক হিসাব সমীকরণ হলো: সম্পদ (Assets) = দায় (Liabilities) + মালিকানাস্বত্ব (Equity)।", null, null),
                McqQuestionEntity(128, 8, "জাবেদাকে হিসাবের কোন বই বলা হয়?", "পাকা বই", "প্রাথমিক বই", "চূড়ান্ত বই", "খতিয়ান বই", "2", "লেনদেন সংঘটিত হওয়ার সাথে সাথে সর্বপ্রথম জাবেদায় লিপিবদ্ধ করা হয়, তাই একে প্রাথমিক বই বলে।", null, null),
                McqQuestionEntity(129, 8, "অগ্রিম ভাড়া প্রদান কোন ধরনের হিসাব?", "ব্যয় হিসাব", "দায় হিসাব", "সম্পদ হিসাব", "আয় হিসাব", "3", "অগ্রিম প্রদত্ত খরচ ভবিষ্যতে সুবিধা দেবে বলে এটি চলতি সম্পদ (Current Asset)।", null, null),
                McqQuestionEntity(130, 8, "রেওয়ামিল (Trial Balance) তৈরির প্রধান উদ্দেশ্য কী?", "নিট লাভ নির্ণয়", "গাণিতিক শুদ্ধতা যাচাই", "নগদ প্রবাহ নির্ণয়", "কর নির্ণয়", "2", "খতিয়ানের জেরগুলোর গাণিতিক শুদ্ধতা যাচাই করার জন্য রেওয়ামিল প্রস্তুত করা হয়।", null, null)
            )
        )

        dao.insertNotes(
            listOf(
                NoteEntity(1, 1, "বিশ্বগ্রাম ও বায়োমেট্রিক্স শর্ট নোট", "<h3>বিশ্বগ্রাম (Global Village)</h3><p>তথ্য ও যোগাযোগ প্রযুক্তির মাধ্যমে সমগ্র বিশ্ব একটি গ্রামে পরিণত হওয়ার ধারণাকে বিশ্বগ্রাম বলে। এর প্রবক্তা <b>মার্শাল ম্যাকলুহান</b>।</p><h3>বায়োমেট্রিক্সের ধরন</h3><ul><li><b>শারীরবৃত্তীয়:</b> ফিঙ্গারপ্রিন্ট, আইরিশ, রেটিনা, ফেস, ডিএনএ।</li><li><b>আচরণগত:</b> ভয়েস রিকগনিশন, সিগনেচার, টাইপিং কী-স্ট্রোক।</li></ul>", "2026-12-01"),
                NoteEntity(2, 2, "সংখ্যা পদ্ধতি ও লজিক গেট চার্ট", "<h3>সংখ্যা পদ্ধতির ভিত্তি (Base)</h3><ul><li>বাইনারি (Binary) = ২ (0, 1)</li><li>অক্টাল (Octal) = ৮ (0–7)</li><li>ডেসিমেল (Decimal) = ১০ (0–9)</li><li>হেক্সাডেসিমেল (Hex) = ১৬ (0–9, A–F)</li></ul><p><b>সার্বজনীন গেট:</b> NAND এবং NOR।</p>", "2026-12-01"),
                NoteEntity(3, 4, "অপরিচিতা গল্পের মূল তথ্যসমূহ", "<p><b>লেখক:</b> রবীন্দ্রনাথ ঠাকুর। <b>প্রথম প্রকাশ:</b> সবুজপত্র (১৯১৪)।</p><p><b>প্রধান চরিত্র:</b> অনুপম (বয়স ২৭), কল্যাণী (বয়স ১৫), শম্ভুনাথ সেন, হরিশ, মামা।</p>", "2026-12-01"),
                NoteEntity(4, 6, "Admission High-Frequency Grammar Rules", "<p><b>Rule 1:</b> It is time / It is high time + Subject + <b>V2</b>.<br/><b>Rule 2:</b> Lest + Subject + <b>should/might + V1</b>.<br/><b>Rule 3:</b> No sooner had + S + V3 ... <b>than</b> + S + V2.</p>", "2026-12-01")
            )
        )

        dao.insertModelTests(
            listOf(
                ModelTestEntity(1, 1, "HSC & Admission Special Model Test - 01", "model-test-1", "বাংলা, ইংরেজি ও ICT পূর্ণাঙ্গ মডেল টেস্ট", 10, 10, 10, isLocked = false, isSynced = true),
                ModelTestEntity(2, 2, "মানবিক বিভাগ মডেল টেস্ট - 01", "model-test-2", "বাংলা ও সাধারণ জ্ঞান যাচাই", 6, 8, 6, isLocked = false, isSynced = true),
                ModelTestEntity(3, 1, "HSC Full Syllabus Grand Test (Paid)", "model-test-3", "প্রিমিয়াম গ্র্যান্ড মডেল টেস্ট", 50, 30, 50, isLocked = true, isSynced = false)
            )
        )

        dao.insertModelTestQuestions(
            listOf(
                ModelTestQuestionEntity(201, 1, "বাইনারি (1010)₂ এর দশমিক মান কত?", "8", "10", "12", "14", "2", "8 + 2 = 10।", null, null),
                ModelTestQuestionEntity(202, 1, "সার্বজনীন গেট কোনটি?", "AND", "OR", "NOR", "XOR", "3", "NAND ও NOR সার্বজনীন গেট।", null, null),
                ModelTestQuestionEntity(203, 1, "It is high time we ___ our study.", "start", "started", "starting", "will start", "2", "It is high time + S + V2।", null, null),
                ModelTestQuestionEntity(204, 1, "'অপরিচিতা' গল্পের কথক কে?", "অনুপম", "হরিশ", "শম্ভুনাথ", "বিনুদা", "1", "গল্পের কথক অনুপম।", null, null),
                ModelTestQuestionEntity(205, 1, "'বিদ্যালয়' এর সন্ধি বিচ্ছেদ কোনটি?", "বিদ্য + আলয়", "বিদ্যা + আলয়", "বিদ্যা + লয়", "বিদ্ + আলয়", "2", "বিদ্যা + আলয় = বিদ্যালয়।", null, null),
                ModelTestQuestionEntity(206, 1, "১ ন্যানোমিটার = কত মিটার?", "10⁻⁶", "10⁻⁹", "10⁻¹²", "10⁻³", "2", "১ ন্যানোমিটার = 10⁻⁹ মিটার।", null, null),
                ModelTestQuestionEntity(207, 1, "He is good ___ English.", "in", "on", "at", "for", "3", "good at = দক্ষ।", null, null),
                ModelTestQuestionEntity(208, 1, "বিশ্বগ্রাম ধারণার প্রবক্তা কে?", "মার্শাল ম্যাকলুহান", "বিল গেটস", "অ্যালান টিউরিং", "স্টিভ জবস", "1", "মার্শাল ম্যাকলুহান।", null, null),
                ModelTestQuestionEntity(209, 1, "বুলিয়ান অ্যালজেব্রায় A + Ā = ?", "0", "1", "A", "Ā", "2", "A + Ā = 1।", null, null),
                ModelTestQuestionEntity(210, 1, "'নাবিক' এর সন্ধি বিচ্ছেদ কোনটি?", "না + বিক", "নৌ + ইক", "নো + ইক", "নব + ইক", "2", "নৌ + ইক = নাবিক।", null, null),

                ModelTestQuestionEntity(211, 2, "মুক্তিযুদ্ধে মোট সেক্টর ছিল কয়টি?", "৯টি", "১০টি", "১১টি", "১২টি", "3", "মোট ১১টি সেক্টর ছিল।", null, null),
                ModelTestQuestionEntity(212, 2, "জাতিসংঘের সদর দপ্তর কোথায়?", "জেনেভা", "প্যারিস", "নিউইয়র্ক", "লন্ডন", "3", "নিউইয়র্ক শহরে।", null, null),
                ModelTestQuestionEntity(213, 2, "জাতীয় সংসদের মোট আসন কতটি?", "৩০০টি", "৩৩০টি", "৩৫০টি", "৪০০টি", "3", "৩০০ + ৫০ = ৩৫০টি।", null, null),
                ModelTestQuestionEntity(214, 2, "বাংলাদেশের দীর্ঘতম নদী কোনটি?", "পদ্মা", "মেঘনা", "যমুনা", "কর্ণফুলী", "2", "মেঘনা।", null, null),
                ModelTestQuestionEntity(215, 2, "'অপরিচিতা' প্রথম কোন পত্রিকায় ছাপা হয়?", "সবুজপত্র", "বঙ্গদর্শন", "কল্লোল", "সমকাল", "1", "সবুজপত্র পত্রিকায়।", null, null),
                ModelTestQuestionEntity(216, 2, "'নীলপদ্ম' কোন সমাস?", "দ্বন্দ্ব", "কর্মধারয়", "বহুব্রীহি", "দ্বিগু", "2", "নীল যে পদ্ম = নীলপদ্ম (কর্মধারয়)।", null, null)
            )
        )

        dao.insertQuestionBanks(
            listOf(
                QuestionBankEntity(1, 4, "NU Business Admission 2024–25", "nu-biz-2024", "জাতীয় বিশ্ববিদ্যালয় ব্যবসায় শিক্ষা প্রশ্নব্যাংক", 4, isLocked = false, isSynced = true),
                QuestionBankEntity(2, 5, "NU Humanities Admission 2024–25", "nu-hum-2024", "জাতীয় বিশ্ববিদ্যালয় মানবিক প্রশ্নব্যাংক", 4, isLocked = false, isSynced = true),
                QuestionBankEntity(3, 1, "DU B-Unit Past Question Bank", "du-b-unit", "ঢাকা বিশ্ববিদ্যালয় বিগত বছরের প্রশ্ন", 4, isLocked = false, isSynced = true)
            )
        )

        dao.insertQuestionBankQuestions(
            listOf(
                QuestionBankQuestionEntity(301, 1, "হিসাব সমীকরণ কোনটি?", "A = L + E", "A = L - E", "E = A + L", "L = A + E", "1", "Assets = Liabilities + Equity।", null, null),
                QuestionBankQuestionEntity(302, 1, "অগ্রিম ভাড়া প্রদান কোন ধরনের হিসাব?", "ব্যয়", "দায়", "সম্পদ", "আয়", "3", "এটি চলতি সম্পদ।", null, null),
                QuestionBankQuestionEntity(303, 1, "জাবেদাকে কী বই বলা হয়?", "পাকা বই", "প্রাথমিক বই", "চূড়ান্ত বই", "নগদান বই", "2", "হিসাবের প্রাথমিক বই।", null, null),
                QuestionBankQuestionEntity(304, 1, "রেওয়ামিল তৈরির উদ্দেশ্য কী?", "লাভ নির্ণয়", "গাণিতিক শুদ্ধতা যাচাই", "নগদ হিসাব", "কর নির্ণয়", "2", "গাণিতিক শুদ্ধতা যাচাই।", null, null),

                QuestionBankQuestionEntity(305, 2, "মুক্তিযুদ্ধে কয়টি সেক্টর ছিল?", "৭টি", "৯টি", "১১টি", "১৪টি", "3", "১১টি সেক্টর ছিল।", null, null),
                QuestionBankQuestionEntity(306, 2, "সংসদের মোট আসন সংখ্যা কত?", "৩০০", "৩৩০", "৩৫০", "৩৪০", "3", "মোট ৩৫০টি।", null, null),
                QuestionBankQuestionEntity(307, 2, "বাংলাদেশের সাংবিধানিক নাম কী?", "বাংলাদেশ প্রজাতন্ত্র", "গণপ্রজাতন্ত্রী বাংলাদেশ", "স্বাধীন বাংলাদেশ", "জনগণের বাংলাদেশ", "2", "গণপ্রজাতন্ত্রী বাংলাদেশ।", null, null),
                QuestionBankQuestionEntity(308, 2, "জাতিসংঘের সদর দপ্তর কোথায়?", "জেনেভা", "নিউইয়র্ক", "লন্ডন", "প্যারিস", "2", "নিউইয়র্ক।", null, null),

                QuestionBankQuestionEntity(309, 3, "Walk fast lest you ___ miss the train.", "will", "would", "should", "can", "3", "'Lest' এর পর সর্বদা 'should/might' বসে।", null, null),
                QuestionBankQuestionEntity(310, 3, "No sooner had we reached the station ___ the train left.", "when", "than", "then", "after", "2", "No sooner had ... than বসে।", null, null),
                QuestionBankQuestionEntity(311, 3, "রবীন্দ্রনাথ ঠাকুর কত সালে নোবেল পুরস্কার পান?", "১৯১১", "১৯১৩", "১৯১৫", "১৯১৭", "2", "১৯১৩ সালে 'গীতাঞ্জলি' কাব্যগ্রন্থের জন্য।", null, null),
                QuestionBankQuestionEntity(312, 3, "HTML-এ সবচেয়ে বড় হেডিং ট্যাগ কোনটি?", "<h6>", "<h1>", "<head>", "<big>", "2", "<h1> হলো সবচেয়ে বড় হেডিং ট্যাগ।", null, null)
            )
        )

        dao.insertCorrectionPosts(
            listOf(
                CorrectionPostEntity(1, "Weekly Revision Exam-6 (ICT) উত্তর সংশোধনী", "প্রশ্ন নং ১৪-এর সঠিক উত্তর (খ) তরল নাইট্রোজেন হবে। সকল পরীক্ষার্থীর স্কোর আপডেট করা হয়েছে।", "Weekly Revision Exam 50 Mark-6", "2026-12-05"),
                CorrectionPostEntity(2, "সাধারণ জ্ঞান - ২৫ প্রশ্ন নং ৮ ব্যাখ্যা আপডেট", "সর্বশেষ পরিসংখ্যান অনুযায়ী সঠিক উত্তর ও ব্যাখ্যা হালনাগাদ করা হয়েছে।", "সাধারণ জ্ঞান - 25", "2026-12-03")
            )
        )

        dao.insertBlogs(
            listOf(
                BlogEntity(1, "ভর্তি পরীক্ষায় নেগেটিভ মার্কিং এড়ানোর ৫টি কার্যকরী কৌশল", "avoid-negative-marking", "<p>ভর্তি পরীক্ষায় প্রতিটি ভুল উত্তরের জন্য ০.২৫ নম্বর কাটা যায়। তাই যেসব প্রশ্নে ২টি অপশন নিয়ে দ্বিধা থাকে শুধুমাত্র সেগুলো ঝুঁকি নিন, আর সম্পূর্ণ অজানা প্রশ্ন স্কিপ করুন।</p>", null, "2026-12-01"),
                BlogEntity(2, "শেষ ৩০ দিনে HSC ICT এ A+ নিশ্চিত করার রুটিন", "hsc-ict-30-days", "<p>প্রতিদিন ১টি অধ্যায়ের নোটস পড়ে কমপক্ষে ৫০টি বোর্ড MCQ প্র্যাকটিস করুন এবং ভুলগুলো Revision সেকশন থেকে রিভিশন দিন।</p>", null, "2026-11-28")
            )
        )
    }
}
