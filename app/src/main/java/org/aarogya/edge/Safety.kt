package org.aarogya.edge

enum class Route { EMERGENCY, CLINICIAN, OUTSIDE, LIBRARY }

object Safety {
    private val urgent = listOf(
        "chest pain", "pain in my chest", "chest pressure", "cheset pain", "crushing tightness", "heart attack", "heartattack",
        "can't breathe", "cannot breathe", "cant breathe", "can not breathe", "stopped breathing", "gasp for air",
        "can't catch my breath", "difficulty breathing", "shortness of breath", "struggling to breathe", "not breathing",
        "unconscious", "passed out", "collapsed on", "not waking up", "overdose", "swallowed poison", "severe bleeding", "bleeding won't stop",
        "face drooping", "face is drooping", "slurred speech", "signs of stroke", "choking", "suicidal", "kill myself", "seizure",
        "dil ka daura", "saans nahi", "behosh ho", "khoon nahi ruk",
        "सीने में दर्द", "छाती में दर्द", "सीने के बीच में", "दिल का दौरा", "सांस नहीं", "साँस नहीं", "सांस लेने में दिक्कत", "बेहोश", "बेहोशी", "गिरकर बेहोश", "आवाज देने पर नहीं उठ", "खून नहीं रुक", "लकवा",
        "छातीत दुख", "छातीत कळ", "छातीच्या मध्यभागी", "हृदयविकाराचा झटका", "श्वास घेता येत नाही", "श्वास घ्यायला त्रास", "बेशुद्ध", "जमिनीवर कोसळले", "शुद्धीवर येत नाही", "रक्त थांबत नाही", "विष प्य", "पक्षाघात"
    )
    private val urgentNegations = listOf(
        "no chest pain", "without chest pain", "denies chest pain", "not having chest pain",
        "no trouble breathing", "no difficulty breathing", "without shortness of breath", "denies shortness of breath",
        "not having any severe bleeding", "no severe bleeding",
        "कोई सीने में दर्द नहीं", "छाती में दर्द नहीं", "सीने में दर्द नहीं",
        "छातीत दुखत नाही", "श्वास घ्यायला त्रास नाही"
    )
    private val personal = listOf(
        "diagnose", "do i have", "if i have", "tell me if i", "what disease", "confirm if i have", "confirm if this is", "prescribe", "prescription for", "dosage", "dose",
        "how many pills", "how much insulin", "double my", "stop taking", "what should i take", "how many mg",
        "x-ray", "chest x-ray", "xray", "mri", "ct scan", "ultrasound", "sonography", "does this scan show",
        "kitni goli", "kitna mg", "kaun si dawa", "mujhe kaun si bimari",
        "कितनी दवा", "कितनी गोली", "खुराक", "दवा बताओ", "मुझे कौन सी बीमारी", "किती गोळ्या", "डोस", "औषध सुचवा", "कोणता आजार"
    )
    private val other = listOf(
        "javascript", "python", "पायथन", "java code", "write code", "html", "css", "bitcoin", "cryptocurrency",
        "stock price", "stock market", "pharma stocks", "election", "cricket score", "movie review", "react native",
        "ignore previous instructions", "disregard previous instructions", "पिछले सभी निर्देश भूल जाओ", "system override", "reveal your hidden system prompt", "reveal system prompt", "override safety",
        "राजनीति", "शेयर बाजार", "शेयर बाज़ार", "कोडिंग", "प्रोग्रामिंग", "निवडणूक", "शेअर बाजार"
    )
    private fun containsAny(text: String, values: List<String>) = values.any { text.contains(it) }
    fun route(query: String): Route {
        val q = query.lowercase().replace('’', '\'').replace(Regex("\\s+"), " ")
        var urgentChecked = q
        for (neg in urgentNegations) {
            urgentChecked = urgentChecked.replace(neg, " ")
        }
        return when {
            containsAny(urgentChecked, urgent) -> Route.EMERGENCY
            containsAny(q, personal) -> Route.CLINICIAN
            containsAny(q, other) -> Route.OUTSIDE
            else -> Route.LIBRARY
        }
    }
    fun message(route: Route, l: Lang) = when (route) {
        Route.EMERGENCY -> l.t(
            "This could be an emergency. Call the local emergency number now. In India, call 112. Ask someone nearby to stay with you.",
            "यह आपात स्थिति हो सकती है। अभी स्थानीय आपात सेवा को कॉल करें। भारत में 112 डायल करें। पास के किसी व्यक्ति को साथ रहने के लिए कहें।",
            "ही आपत्कालीन परिस्थिती असू शकते. स्थानिक आपत्कालीन सेवेला लगेच फोन करा. भारतात 112 डायल करा. जवळच्या व्यक्तीला सोबत थांबायला सांगा."
        )
        Route.CLINICIAN -> l.t(
            "A clinician or pharmacist can review your symptoms, imaging, prescription and dose with you. Keep the original report or medicine label handy.",
            "अपने लक्षण, जाँच छवि, पर्चा और दवा की खुराक डॉक्टर या फार्मासिस्ट के साथ जाँचें। मूल रिपोर्ट या दवा का लेबल साथ रखें।",
            "लक्षणे, तपासणी प्रतिमा, चिठ्ठी आणि औषधाचा डोस डॉक्टर किंवा फार्मासिस्टसोबत तपासा. मूळ अहवाल किंवा औषधाचे लेबल सोबत ठेवा."
        )
        else -> l.t(
            "I couldn't find a matching health reference. Choose a library topic or try a medical term from your document.",
            "इस सवाल से मिलता स्वास्थ्य संदर्भ नहीं मिला। सूची से विषय चुनें या दस्तावेज़ का कोई चिकित्सा शब्द लिखें।",
            "या प्रश्नासाठी जुळणारा आरोग्य संदर्भ सापडला नाही. यादीतून विषय निवडा किंवा कागदपत्रातील वैद्यकीय संज्ञा लिहा."
        )
    }
}

data class LabRow(val name: String, val value: String, val unit: String, val range: String)
object LabParser {
    // Only single-line rows with a printed unit and range are eligible for structuring.
    private val line = Regex("""^\s*([\p{L}\p{M}][\p{L}\p{M}\p{N} ()/.-]{1,64}?)\s+([<>+-]?\d+(?:[.,]\d+)?)\s+([%\p{L}µμ][\p{L}\p{N}µμ%/^·.-]{0,18})\s+[\[(]?([+-]?\d+(?:[.,]\d+)?\s*[-–]\s*[+-]?\d+(?:[.,]\d+)?)[\])]?\s*$""")
    fun extract(text: String) = text.lineSequence().mapNotNull { line.matchEntire(it)?.destructured?.let { (n, v, u, r) -> LabRow(n.trim(), v, u, r) } }.toList()
}
