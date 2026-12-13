package lab.vtriage.core

/**
 * Starter protocol shipped with the app so it works on first launch.
 * It is a TEMPLATE for the facility to review: every question, option, route, colour, precaution and instruction
 * is editable in Admin → Questions / Routes, and the app shows "not yet approved" until an approver is recorded.
 * Content follows widely published ED streaming / infection-control-at-triage practice (see DECISIONS.md D-101);
 * it contains no locations, room numbers, scores or thresholds.
 */
object Starter {

    const val CRITICAL = "critical"
    const val ISOLATION = "isolation"
    const val RESPIRATORY = "respiratory"
    const val MINOR_TRAUMA = "minor_trauma"
    const val FAST_TRACK = "fast_track"
    const val GENERAL = "general"

    private fun o(
        id: String, ar: String, en: String, icon: String = "", tone: Tone = Tone.NEUTRAL, route: String? = null,
        next: List<String> = emptyList(), prec: List<String> = emptyList(), flag: LText = LText(), exclusive: Boolean = false,
    ) = OptionDef(id, lt(ar, en), icon, tone, route, next, prec, flag, exclusive)

    private val URGENT = lt("يحتاج تقييمًا عاجلًا", "Needs urgent assessment")

    val routes = listOf(
        RouteDef(
            CRITICAL, lt("الحالات الحرجة", "Critical"), lt("حرجة", "Critical"), 0xFFE5484D, "critical", 100,
            instructions = listOf(
                lt("انقل المريض فورًا إلى منطقة الحالات الحرجة", "Move the patient to the critical area now"),
                lt("أبلغ الطبيب / فريق الإنعاش حسب إجراء المنشأة", "Alert the doctor / resuscitation team per facility procedure"),
                lt("لا تؤخّر النقل لاستكمال الأسئلة", "Do not delay transfer to finish questions"),
            ),
            precautions = listOf("resus"), immediate = true,
        ),
        RouteDef(
            ISOLATION, lt("العزل", "Isolation"), lt("عزل", "Isolation"), 0xFFF2994A, "isolation", 80,
            instructions = listOf(
                lt("ضع كمامًا جراحيًا للمريض فورًا", "Give the patient a surgical mask now"),
                lt("وجّه المريض إلى غرفة العزل دون المرور بالانتظار العام", "Take the patient to isolation, bypassing the general waiting area"),
                lt("طبّق الاحتياطات الموضحة أدناه", "Apply the precautions shown below"),
            ),
            precautions = listOf("mask"),
        ),
        RouteDef(
            RESPIRATORY, lt("المسار التنفسي", "Respiratory"), lt("تنفسي", "Respiratory"), 0xFFE9B949, "respiratory", 60,
            instructions = listOf(
                lt("أعطِ المريض كمامًا جراحيًا", "Give the patient a surgical mask"),
                lt("وجّهه إلى انتظار المسار التنفسي مع ترك مسافة عن الآخرين", "Direct to respiratory waiting, spaced from others"),
            ),
            precautions = listOf("mask", "droplet"),
        ),
        RouteDef(
            MINOR_TRAUMA, lt("الإصابات البسيطة", "Minor trauma"), lt("إصابات", "Minor trauma"), 0xFF9B7BE8, "minor_trauma", 40,
            instructions = listOf(
                lt("وجّه المريض إلى منطقة الإصابات البسيطة", "Direct the patient to the minor-trauma area"),
                lt("أعد التقييم إذا ازداد الألم أو النزيف", "Re-assess if pain or bleeding increases"),
            ),
        ),
        RouteDef(
            FAST_TRACK, lt("المسار السريع", "Fast track"), lt("سريع", "Fast track"), 0xFF4C9EEB, "fast_track", 30,
            instructions = listOf(lt("وجّه المريض إلى المسار السريع", "Direct the patient to fast track")),
        ),
        RouteDef(
            GENERAL, lt("المسار العام", "General"), lt("عام", "General"), 0xFF2FB59A, "general", 10,
            instructions = listOf(lt("وجّه المريض إلى الانتظار العام لاستكمال الفرز", "Direct the patient to general waiting for full triage")),
        ),
    )

    val precautions = listOf(
        PrecautionDef("resus", lt("تفعيل فريق الإنعاش", "Activate resuscitation team"), "team", 0xFFE5484D, lt("حسب إجراء المنشأة", "Per facility procedure")),
        PrecautionDef("mask", lt("كمام جراحي للمريض", "Surgical mask for patient"), "mask", 0xFF4C9EEB),
        PrecautionDef("droplet", lt("احتياطات رذاذية", "Droplet precautions"), "droplet", 0xFFE9B949, lt("كمام جراحي للطاقم ومسافة متر على الأقل", "Staff surgical mask, at least 1 m spacing")),
        PrecautionDef("airborne", lt("احتياطات هوائية", "Airborne precautions"), "air", 0xFFF2994A, lt("كمام N95 للطاقم وغرفة عزل هوائي", "Staff N95 respirator and airborne isolation room")),
        PrecautionDef("contact", lt("احتياطات تلامسية", "Contact precautions"), "hand", 0xFF9B7BE8, lt("قفازات ورداء ونظافة اليدين", "Gloves, gown and hand hygiene")),
    )

    val questions = listOf(
        QuestionDef(
            "danger", lt("هل توجد أي علامة خطر الآن؟", "Any danger sign right now?"),
            lt("اختر كل ما ينطبق — أي علامة تنقل المريض للحالات الحرجة فورًا", "Select all that apply — any sign sends the patient to Critical at once"),
            "critical", Kind.MULTI, tag = lt("علامات الخطر", "Danger signs"),
            options = listOf(
                o("unresponsive", "لا يستجيب / فاقد الوعي", "Unresponsive / unconscious", "unconscious", Tone.DANGER, CRITICAL),
                o("breathing", "ضيق تنفس شديد أو زرقة", "Severe breathing difficulty or cyanosis", "breath", Tone.DANGER, CRITICAL),
                o("bleeding", "نزيف شديد لا يتوقف", "Severe uncontrolled bleeding", "blood", Tone.DANGER, CRITICAL),
                o("chest", "ألم صدر شديد", "Severe chest pain", "heart", Tone.DANGER, CRITICAL),
                o("stroke", "علامات جلطة دماغية", "Stroke signs (face, arm, speech)", "brain", Tone.DANGER, CRITICAL),
                o("seizure", "تشنّج الآن", "Seizing now", "bolt", Tone.DANGER, CRITICAL),
                o("major", "إصابة أو حادث خطير", "Major injury or serious accident", "crash", Tone.DANGER, CRITICAL),
                o("none", "لا توجد علامات خطر", "No danger signs", "check", Tone.YES, next = listOf("complaint"), exclusive = true),
            ),
        ),
        QuestionDef(
            "complaint", lt("ما سبب الزيارة الرئيسي؟", "Main reason for the visit?"),
            lt("اختر الأقرب لما تراه", "Pick what best matches what you see"), "person", tag = lt("سبب الزيارة", "Reason"),
            options = listOf(
                o("resp", "أعراض تنفسية", "Respiratory symptoms", "lungs", next = listOf("resp_severity")),
                o("fever_rash", "حرارة مع طفح جلدي", "Fever with rash", "rash", Tone.DANGER, ISOLATION, prec = listOf("airborne", "contact")),
                o("gi", "إسهال أو استفراغ", "Diarrhoea or vomiting", "stomach", next = listOf("gi")),
                o("trauma", "إصابة / سقوط / جرح", "Injury / fall / wound", "injury", next = listOf("trauma_severity")),
                o("pain", "ألم", "Pain", "pain", next = listOf("pain")),
                o("minor", "شكوى بسيطة ومستقرة", "Simple, stable complaint", "pill", next = listOf("simple")),
                o("other", "أخرى", "Other", "more", route = GENERAL),
            ),
        ),
        QuestionDef(
            "resp_severity", lt("هل يتكلم المريض بجمل كاملة دون تعب؟", "Can the patient speak in full sentences?"),
            icon = "breath", tag = lt("شدة التنفس", "Breathing"),
            options = listOf(
                o("yes", "نعم", "Yes", "check", Tone.YES, next = listOf("resp_isolation")),
                o("no", "لا", "No", "close", Tone.DANGER, CRITICAL),
                o("unsure", "غير متأكد", "Not sure", "unknown", Tone.UNKNOWN, CRITICAL),
            ),
        ),
        QuestionDef(
            "resp_isolation", lt("هل يوجد أي مما يلي؟", "Is any of the following present?"),
            lt("اختر كل ما ينطبق", "Select all that apply"), "isolation", Kind.MULTI, tag = lt("فحص العدوى", "Infection screen"),
            options = listOf(
                o("rash", "طفح جلدي مع الحرارة", "Rash with fever", "rash", Tone.DANGER, ISOLATION, prec = listOf("airborne", "contact")),
                o("tb", "كحة أكثر من أسبوعين أو دم مع الكحة أو نقص وزن وتعرّق ليلي", "Cough > 2 weeks, coughing blood, or weight loss & night sweats", "cough", Tone.DANGER, ISOLATION, prec = listOf("airborne")),
                o("exposure", "مخالطة حالة حصبة أو جدري ماء أو سل", "Contact with measles, chickenpox or TB case", "people", Tone.DANGER, ISOLATION, prec = listOf("airborne")),
                o("none", "لا شيء مما سبق", "None of these", "check", Tone.YES, RESPIRATORY, exclusive = true),
            ),
        ),
        QuestionDef(
            "gi", lt("هل يوجد جفاف شديد أو خمول أو دم في البراز أو القيء؟", "Severe dehydration, lethargy, or blood in stool/vomit?"),
            icon = "stomach", tag = lt("شدة الإسهال/القيء", "GI severity"),
            options = listOf(
                o("yes", "نعم", "Yes", "warning", Tone.DANGER, GENERAL, prec = listOf("contact"), flag = URGENT),
                o("no", "لا", "No", "check", Tone.YES, ISOLATION, prec = listOf("contact")),
                o("unsure", "غير متأكد", "Not sure", "unknown", Tone.UNKNOWN, GENERAL, prec = listOf("contact"), flag = URGENT),
            ),
        ),
        QuestionDef(
            "trauma_severity", lt("هل يوجد أي مما يلي؟", "Is any of the following present?"),
            lt("اختر كل ما ينطبق", "Select all that apply"), "injury", Kind.MULTI, tag = lt("شدة الإصابة", "Injury severity"),
            options = listOf(
                o("high_energy", "حادث سرعة عالية أو سقوط من ارتفاع", "High-speed crash or fall from height", "crash", Tone.DANGER, CRITICAL),
                o("head", "إصابة رأس مع فقدان وعي أو قيء", "Head injury with loss of consciousness or vomiting", "head", Tone.DANGER, CRITICAL),
                o("deformity", "تشوّه واضح أو كسر مفتوح", "Obvious deformity or open fracture", "bone", Tone.DANGER, CRITICAL),
                o("bleed", "نزيف غير متحكّم به", "Uncontrolled bleeding", "blood", Tone.DANGER, CRITICAL),
                o("burn", "حرق كبير أو في الوجه أو اليدين", "Large burn, or burn to face or hands", "burn", Tone.DANGER, CRITICAL),
                o("none", "لا شيء مما سبق", "None of these", "check", Tone.YES, next = listOf("trauma_walk"), exclusive = true),
            ),
        ),
        QuestionDef(
            "trauma_walk", lt("هل يمشي المريض دون مساعدة؟", "Is the patient walking unaided?"),
            icon = "walk", tag = lt("الحركة", "Mobility"),
            options = listOf(
                o("yes", "نعم يمشي", "Yes, walking", "walk", Tone.YES, MINOR_TRAUMA),
                o("no", "لا — يحتاج كرسيًا أو نقالة", "No — needs chair or stretcher", "wheelchair", Tone.NO, GENERAL, flag = lt("يحتاج كرسيًا أو نقالة", "Needs chair or stretcher")),
            ),
        ),
        QuestionDef(
            "pain", lt("كيف يبدو الألم؟", "How does the pain look?"),
            icon = "pain", tag = lt("الألم", "Pain"),
            options = listOf(
                o("severe", "شديد أو مفاجئ", "Severe or sudden", "warning", Tone.DANGER, GENERAL, flag = URGENT),
                o("moderate", "متوسط", "Moderate", "pain", Tone.NEUTRAL, GENERAL),
                o("mild", "خفيف ومستقر", "Mild and stable", "check", Tone.YES, FAST_TRACK),
            ),
        ),
        QuestionDef(
            "simple", lt("هل حالته مستقرة ويمشي ولا يحتاج سريرًا؟", "Stable, walking, and does not need a bed?"),
            icon = "fast_track", tag = lt("الاستقرار", "Stability"),
            options = listOf(
                o("yes", "نعم", "Yes", "check", Tone.YES, FAST_TRACK),
                o("no", "لا", "No", "close", Tone.NO, GENERAL),
            ),
        ),
    )

    val overrideReasons = listOf(
        lt("تقدير سريري من الممرض", "Nurse clinical judgement"),
        lt("تغيّرت حالة المريض", "Patient condition changed"),
        lt("المسار المقترح ممتلئ أو مغلق", "Proposed route full or closed"),
        lt("بتوجيه من الطبيب", "Directed by physician"),
        lt("سبب آخر", "Other reason"),
    )

    val protocol = Protocol(
        title = lt("بروتوكول الفرز البصري", "Visual triage protocol"),
        routes = routes, precautions = precautions, questions = questions,
        entry = listOf("danger"), fallbackRoute = GENERAL, overrideReasons = overrideReasons,
        notes = lt("نسخة أولية قابلة للتعديل — راجعها واعتمدها من لوحة الإدارة", "Starter template — review and approve in Admin"),
    )
}
