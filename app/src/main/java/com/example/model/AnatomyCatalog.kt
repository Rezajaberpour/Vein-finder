package com.example.model

import kotlin.math.cos
import kotlin.math.sin

object AnatomyCatalog {

  val veins: List<VeinSegment> = buildList {
    // 1. Median Cubital Vein (Anterior Cubital Fossa - Primary Venipuncture & IV)
    add(
      VeinSegment(
        id = "median_cubital",
        nameFa = "ورید مدین کوبیتال",
        nameLatin = "Vena mediana cubiti",
        region = ArmRegion.FOREARM_VOLAR,
        category = VesselCategory.SUPERFICIAL_TARGET,
        suitability = IvSuitability.PRIMARY,
        recommendedGauge = "18G – 20G",
        depthMm = 2.8f,
        diameterMm = 4.3f,
        clinicalNoteFa =
          "بهترین و پایدارترین سیاهرگ برای خون‌گیری و اتصال سریع سرم در ناحیه آرنج؛ دارای دیواره ضخیم و کمترین تحرک.",
        baseWidthWeight = 1.38f,
        points3D =
          listOf(
            Vec3(-0.22f, -0.78f, 0.21f),
            Vec3(-0.11f, -0.85f, 0.225f),
            Vec3(0.01f, -0.90f, 0.23f),
            Vec3(0.13f, -0.94f, 0.22f),
            Vec3(0.24f, -0.98f, 0.20f),
          ),
        labelPointIndex = 2,
      )
    )

    // 2. Cephalic Vein (Lateral Forearm & Radial Wrist - Primary IV)
    add(
      VeinSegment(
        id = "cephalic",
        nameFa = "ورید سفالیک",
        nameLatin = "Vena cephalica",
        region = ArmRegion.FOREARM_VOLAR,
        category = VesselCategory.SUPERFICIAL_TARGET,
        suitability = IvSuitability.PRIMARY,
        recommendedGauge = "18G – 22G",
        depthMm = 2.4f,
        diameterMm = 3.7f,
        clinicalNoteFa =
          "مسیر طولی در سمت خارجی (شست) ساعد؛ گزینه طلایی برای آنژیوکت و سرم طولانی‌مدت چون روی مچ خم نمی‌شود.",
        baseWidthWeight = 1.25f,
        points3D =
          listOf(
            Vec3(-0.25f, -0.98f, 0.19f),
            Vec3(-0.26f, -0.78f, 0.18f),
            Vec3(-0.27f, -0.56f, 0.16f),
            Vec3(-0.25f, -0.34f, 0.12f),
            Vec3(-0.22f, -0.14f, 0.04f),
            Vec3(-0.19f, 0.05f, -0.12f),
            Vec3(-0.16f, 0.24f, -0.18f),
          ),
        labelPointIndex = 2,
      )
    )

    // 3. Basilic Vein (Medial Forearm - Caution near nerve/artery)
    add(
      VeinSegment(
        id = "basilic",
        nameFa = "ورید بازیلیک",
        nameLatin = "Vena basilica",
        region = ArmRegion.FOREARM_VOLAR,
        category = VesselCategory.SUPERFICIAL_TARGET,
        suitability = IvSuitability.CAUTION,
        recommendedGauge = "20G – 22G",
        depthMm = 3.4f,
        diameterMm = 3.5f,
        clinicalNoteFa =
          "در سمت داخلی ساعد قرار دارد؛ مستعد لغزش بوده و در قسمت بالایی به شریان براکیال و عصب مدین نزدیک است.",
        baseWidthWeight = 1.15f,
        points3D =
          listOf(
            Vec3(0.25f, -1.00f, 0.18f),
            Vec3(0.26f, -0.78f, 0.17f),
            Vec3(0.25f, -0.55f, 0.15f),
            Vec3(0.22f, -0.32f, 0.09f),
            Vec3(0.19f, -0.12f, -0.02f),
            Vec3(0.17f, 0.10f, -0.16f),
          ),
        labelPointIndex = 2,
      )
    )

    // 4. Median Antebrachial Vein (Central Volar Forearm)
    add(
      VeinSegment(
        id = "median_antebrachial",
        nameFa = "ورید مدین ساعد",
        nameLatin = "Vena mediana antebrachii",
        region = ArmRegion.FOREARM_VOLAR,
        category = VesselCategory.SUPERFICIAL_BRANCH,
        suitability = IvSuitability.SECONDARY,
        recommendedGauge = "22G",
        depthMm = 2.1f,
        diameterMm = 2.6f,
        clinicalNoteFa =
          "از شبکه وریدی کف دست منشأ گرفته و در خط میانی سطح قدامی ساعد بالا می‌آید؛ مناسب برای رگ‌گیری با نیدل ظریف.",
        baseWidthWeight = 0.92f,
        points3D =
          listOf(
            Vec3(0.02f, -0.10f, 0.15f),
            Vec3(0.01f, -0.32f, 0.19f),
            Vec3(-0.02f, -0.56f, 0.21f),
            Vec3(-0.01f, -0.76f, 0.22f),
            Vec3(0.01f, -0.90f, 0.23f),
          ),
        labelPointIndex = 2,
      )
    )

    // 5. Dorsal Venous Arch (Back of Hand - Classic Angiocath / Serum Site)
    add(
      VeinSegment(
        id = "dorsal_venous_arch",
        nameFa = "قوس وریدی پشت دست",
        nameLatin = "Rete venosum dorsale manus",
        region = ArmRegion.HAND_DORSAL,
        category = VesselCategory.SUPERFICIAL_TARGET,
        suitability = IvSuitability.PRIMARY,
        recommendedGauge = "20G – 22G",
        depthMm = 1.8f,
        diameterMm = 3.1f,
        clinicalNoteFa =
          "شبکه قوسی شکل در پشت دست که به رگ‌های سفالیک و بازیلیک می‌پیوندد؛ محل رایج نصب آنژیوکت و سرم بزرگسالان.",
        baseWidthWeight = 1.22f,
        points3D =
          listOf(
            Vec3(-0.18f, 0.16f, -0.18f),
            Vec3(-0.12f, 0.28f, -0.20f),
            Vec3(-0.02f, 0.34f, -0.21f),
            Vec3(0.09f, 0.30f, -0.20f),
            Vec3(0.16f, 0.18f, -0.17f),
          ),
        labelPointIndex = 2,
      )
    )

    // 6. Dorsal Metacarpal Veins (3 main dorsal hand tributaries)
    add(
      VeinSegment(
        id = "dorsal_metacarpal_index",
        nameFa = "ورید متاکارپال پشتی (رادیا)",
        nameLatin = "Venae metacarpales dorsales II",
        region = ArmRegion.HAND_DORSAL,
        category = VesselCategory.SUPERFICIAL_TARGET,
        suitability = IvSuitability.SECONDARY,
        recommendedGauge = "22G – 24G",
        depthMm = 1.5f,
        diameterMm = 2.4f,
        clinicalNoteFa =
          "بین استخوان‌های کف‌دستی دوم و سوم در پشت دست؛ مناسب برای آنژیوکت آبی/زرد در بیماران با رگ‌های ظریف.",
        baseWidthWeight = 0.96f,
        points3D =
          listOf(
            Vec3(-0.12f, 0.56f, -0.17f),
            Vec3(-0.11f, 0.43f, -0.19f),
            Vec3(-0.09f, 0.31f, -0.20f),
            Vec3(-0.14f, 0.15f, -0.18f),
            Vec3(-0.19f, -0.04f, -0.14f),
          ),
        labelPointIndex = 1,
      )
    )

    add(
      VeinSegment(
        id = "dorsal_metacarpal_ulnar",
        nameFa = "ورید متاکارپال پشتی (چهارم)",
        nameLatin = "Venae metacarpales dorsales IV",
        region = ArmRegion.HAND_DORSAL,
        category = VesselCategory.SUPERFICIAL_BRANCH,
        suitability = IvSuitability.SECONDARY,
        recommendedGauge = "22G – 24G",
        depthMm = 1.6f,
        diameterMm = 2.3f,
        clinicalNoteFa =
          "شاخه پشتی سمت انگشت حلقه و کوچک که به ورید بازیلیک تخلیه می‌شود؛ هنگام فیکس‌کردن آنژیوکت به مفصل توجه شود.",
        baseWidthWeight = 0.88f,
        points3D =
          listOf(
            Vec3(0.08f, 0.54f, -0.16f),
            Vec3(0.09f, 0.42f, -0.185f),
            Vec3(0.09f, 0.30f, -0.20f),
            Vec3(0.14f, 0.12f, -0.17f),
            Vec3(0.18f, -0.06f, -0.12f),
          ),
        labelPointIndex = 1,
      )
    )

    // 7. Accessory Cephalic Vein (Dorsal forearm-to-wrist bridge)
    add(
      VeinSegment(
        id = "accessory_cephalic",
        nameFa = "ورید سفالیک فرعی",
        nameLatin = "Vena cephalica accessoria",
        region = ArmRegion.WRIST,
        category = VesselCategory.SUPERFICIAL_BRANCH,
        suitability = IvSuitability.SECONDARY,
        recommendedGauge = "20G – 22G",
        depthMm = 2.2f,
        diameterMm = 2.7f,
        clinicalNoteFa =
          "شاخه خلفی-خارجی ساعد که از پشت مچ دست بالا آمده و در میانه ساعد به سفالیک اصلی متصل می‌شود.",
        baseWidthWeight = 0.90f,
        points3D =
          listOf(
            Vec3(-0.04f, 0.20f, -0.19f),
            Vec3(-0.11f, 0.02f, -0.18f),
            Vec3(-0.17f, -0.22f, -0.14f),
            Vec3(-0.24f, -0.46f, 0.02f),
            Vec3(-0.27f, -0.60f, 0.16f),
          ),
        labelPointIndex = 2,
      )
    )

    // 8. Palmar / Anterior Wrist Venous Plexus
    add(
      VeinSegment(
        id = "anterior_wrist_plexus",
        nameFa = "شبکه وریدی قدامی مچ",
        nameLatin = "Plexus venosus palmaris",
        region = ArmRegion.WRIST,
        category = VesselCategory.SUPERFICIAL_BRANCH,
        suitability = IvSuitability.CAUTION,
        recommendedGauge = "24G (فقط اضطراری)",
        depthMm = 1.4f,
        diameterMm = 1.9f,
        clinicalNoteFa =
          "سطح قدامی مچ دست بسیار حساس است و عصب مدین و شریان رادیال در مجاورت آن هستند؛ برای اتصال سرم توصیه نمی‌شود.",
        baseWidthWeight = 0.72f,
        points3D =
          listOf(
            Vec3(-0.12f, 0.05f, 0.14f),
            Vec3(-0.06f, -0.05f, 0.15f),
            Vec3(0.02f, -0.10f, 0.15f),
            Vec3(0.10f, -0.06f, 0.145f),
            Vec3(0.15f, 0.04f, 0.135f),
          ),
        labelPointIndex = 2,
      )
    )

    // 9. Deep Radial Artery (Deep Layer - Caution / Avoid IV)
    add(
      VeinSegment(
        id = "radial_artery",
        nameFa = "شریان حیاتی رادیال",
        nameLatin = "Arteria radialis",
        region = ArmRegion.WRIST,
        category = VesselCategory.DEEP_ARTERY,
        suitability = IvSuitability.AVOID,
        recommendedGauge = "ممنوع برای سرم",
        depthMm = 5.5f,
        diameterMm = 2.6f,
        clinicalNoteFa =
          "سرخرگ نبض‌دار سمت شست مچ دست؛ تزریق اشتباهی سرم در شریان باعث ایسکمی شدید و آسیب بافتی می‌شود.",
        baseWidthWeight = 1.12f,
        points3D =
          listOf(
            Vec3(-0.04f, -0.96f, 0.09f),
            Vec3(-0.09f, -0.78f, 0.11f),
            Vec3(-0.13f, -0.56f, 0.11f),
            Vec3(-0.16f, -0.34f, 0.11f),
            Vec3(-0.15f, -0.10f, 0.12f),
            Vec3(-0.13f, 0.08f, 0.09f),
            Vec3(-0.14f, 0.22f, 0.05f),
          ),
        labelPointIndex = 4,
      )
    )

    // 10. Deep Ulnar Artery
    add(
      VeinSegment(
        id = "ulnar_artery",
        nameFa = "شریان حیاتی اولنار",
        nameLatin = "Arteria ulnaris",
        region = ArmRegion.FOREARM_VOLAR,
        category = VesselCategory.DEEP_ARTERY,
        suitability = IvSuitability.AVOID,
        recommendedGauge = "ممنوع برای سرم",
        depthMm = 6.2f,
        diameterMm = 2.5f,
        clinicalNoteFa =
          "سرخرگ عمقی سمت داخلی ساعد در مجاورت عصب اولنار؛ همیشه قبل از رگ‌گیری از نبود نبض اطمینان حاصل کنید.",
        baseWidthWeight = 1.05f,
        points3D =
          listOf(
            Vec3(0.02f, -0.96f, 0.08f),
            Vec3(0.09f, -0.76f, 0.09f),
            Vec3(0.14f, -0.54f, 0.09f),
            Vec3(0.15f, -0.32f, 0.10f),
            Vec3(0.14f, -0.10f, 0.11f),
            Vec3(0.12f, 0.08f, 0.09f),
            Vec3(0.10f, 0.24f, 0.08f),
          ),
        labelPointIndex = 3,
      )
    )

    // 11. Brachial Artery (Cubital Fossa bifurcation - Critical safety landmark)
    add(
      VeinSegment(
        id = "brachial_artery",
        nameFa = "شریان حیاتی براکیال",
        nameLatin = "Arteria brachialis",
        region = ArmRegion.FOREARM_VOLAR,
        category = VesselCategory.DEEP_ARTERY,
        suitability = IvSuitability.AVOID,
        recommendedGauge = "منطقه حیاتی ممنوعه",
        depthMm = 6.8f,
        diameterMm = 3.8f,
        clinicalNoteFa =
          "شریان اصلی بازویی در عمق ورید مدین کوبیتال؛ در حفره آرنج به شریان رادیال و اولنار منشعب می‌شود.",
        baseWidthWeight = 1.32f,
        points3D =
          listOf(
            Vec3(-0.01f, -1.08f, 0.12f),
            Vec3(-0.01f, -1.01f, 0.11f),
            Vec3(-0.01f, -0.96f, 0.09f),
          ),
        labelPointIndex = 1,
      )
    )

    // 12. Superficial Palmar Arterial Arch
    add(
      VeinSegment(
        id = "palmar_arterial_arch",
        nameFa = "قوس شریانی کف دست",
        nameLatin = "Arcus palmaris superficialis",
        region = ArmRegion.HAND_DORSAL,
        category = VesselCategory.DEEP_ARTERY,
        suitability = IvSuitability.AVOID,
        recommendedGauge = "ممنوع برای سرم",
        depthMm = 4.6f,
        diameterMm = 2.1f,
        clinicalNoteFa =
          "قوس خون‌رسان کف دست و انگشتان؛ تغذیه شریانی انگشتان از این قوس انجام می‌شود.",
        baseWidthWeight = 0.88f,
        points3D =
          listOf(
            Vec3(-0.14f, 0.22f, 0.06f),
            Vec3(-0.06f, 0.30f, 0.08f),
            Vec3(0.02f, 0.31f, 0.08f),
            Vec3(0.09f, 0.27f, 0.08f),
            Vec3(0.11f, 0.18f, 0.08f),
          ),
        labelPointIndex = 2,
      )
    )
  }

  val muscles: List<MuscleGroup> = listOf(
    MuscleGroup(
      id = "brachioradialis",
      nameFa = "ماهیچه بازویی‌زنداعلایی",
      nameLatin = "M. brachioradialis",
      functionFa = "خم‌کننده ساعد و محافظ کناری ورید سفالیک",
      center3D = Vec3(-0.19f, -0.60f, 0.09f),
      radiusX = 0.11f,
      radiusY = 0.34f,
      radiusZ = 0.10f,
      tiltAngleDeg = -5f,
      colorHex = 0xFF9E3A42,
      fiberPoints3D = generateMuscleFibers(Vec3(-0.19f, -0.60f, 0.09f), 0.08f, 0.31f, -0.05f),
    ),
    MuscleGroup(
      id = "flexor_carpi_radialis",
      nameFa = "ماهیچه تاشونده مچ به زنداعلایی",
      nameLatin = "M. flexor carpi radialis",
      functionFa = "تاشونده مچ؛ ورید مدین ساعد از روی نیام آن عبور می‌کند",
      center3D = Vec3(-0.02f, -0.52f, 0.11f),
      radiusX = 0.10f,
      radiusY = 0.30f,
      radiusZ = 0.09f,
      tiltAngleDeg = 4f,
      colorHex = 0xFFB0434C,
      fiberPoints3D = generateMuscleFibers(Vec3(-0.02f, -0.52f, 0.11f), 0.07f, 0.27f, 0.04f),
    ),
    MuscleGroup(
      id = "flexor_carpi_ulnaris",
      nameFa = "ماهیچه تاشونده مچ به زندزیرین",
      nameLatin = "M. flexor carpi ulnaris",
      functionFa = "تاشونده داخلی مچ؛ بستر عمقی ورید بازیلیک",
      center3D = Vec3(0.17f, -0.56f, 0.08f),
      radiusX = 0.10f,
      radiusY = 0.32f,
      radiusZ = 0.09f,
      tiltAngleDeg = 6f,
      colorHex = 0xFF94333B,
      fiberPoints3D = generateMuscleFibers(Vec3(0.17f, -0.56f, 0.08f), 0.07f, 0.29f, 0.05f),
    ),
    MuscleGroup(
      id = "extensor_digitorum",
      nameFa = "ماهیچه بازکننده انگشتان",
      nameLatin = "M. extensor digitorum",
      functionFa = "بازکننده انگشتان در پشت ساعد؛ تاندون‌های آن زیر قوس وریدی پشت دست می‌گذرند",
      center3D = Vec3(0.00f, -0.48f, -0.11f),
      radiusX = 0.15f,
      radiusY = 0.34f,
      radiusZ = 0.09f,
      tiltAngleDeg = 0f,
      colorHex = 0xFFA63D46,
      fiberPoints3D = generateMuscleFibers(Vec3(0.00f, -0.48f, -0.11f), 0.11f, 0.30f, 0f),
    ),
    MuscleGroup(
      id = "thenar_eminence",
      nameFa = "برجستگی ماهیچه‌ای شست (تنار)",
      nameLatin = "Eminentia thenaris",
      functionFa = "کنترل حرکات شست در کف دست",
      center3D = Vec3(-0.15f, 0.22f, 0.09f),
      radiusX = 0.11f,
      radiusY = 0.15f,
      radiusZ = 0.07f,
      tiltAngleDeg = -18f,
      colorHex = 0xFFB84952,
      fiberPoints3D = generateMuscleFibers(Vec3(-0.15f, 0.22f, 0.09f), 0.07f, 0.12f, -0.15f),
    ),
  )

  val ivTargetSites: List<IvTargetSite> = listOf(
    IvTargetSite(
      id = "iv_median_cubital",
      veinId = "median_cubital",
      titleFa = "نقطه سرم چین آرنج (مدین کوبیتال)",
      subtitleFa = "اولویت اول خون‌گیری و سرم‌تراپی فوری",
      position3D = Vec3(0.01f, -0.90f, 0.23f),
      suitability = IvSuitability.PRIMARY,
      recommendedGauge = "آنژیوکت سبز ۱۸G یا صورتی ۲۰G",
      optimalAngleMin = 15f,
      optimalAngleMax = 30f,
      targetDepthMm = 2.8f,
      clinicalTipFa = "سوزن را با زاویه ۲۰ تا ۲۵ درجه و اریب رو به بالا وارد کنید تا فلاش‌بک خون مشاهده شود.",
    ),
    IvTargetSite(
      id = "iv_cephalic_forearm",
      veinId = "cephalic",
      titleFa = "نقطه سرم ساعد (ورید سفالیک)",
      subtitleFa = "بهترین محل اتصال سرم طولانی‌مدت",
      position3D = Vec3(-0.27f, -0.56f, 0.16f),
      suitability = IvSuitability.PRIMARY,
      recommendedGauge = "آنژیوکت صورتی ۲۰G",
      optimalAngleMin = 15f,
      optimalAngleMax = 28f,
      targetDepthMm = 2.4f,
      clinicalTipFa = "پوست را با دست غیرغالب به سمت پایین بکشید تا ورید سفالیک فیکس شود.",
    ),
    IvTargetSite(
      id = "iv_dorsal_arch",
      veinId = "dorsal_venous_arch",
      titleFa = "نقطه سرم پشت دست (قوس وریدی)",
      subtitleFa = "پرکاربردترین نقطه سرم سرپایی و بستری",
      position3D = Vec3(-0.02f, 0.34f, -0.21f),
      suitability = IvSuitability.PRIMARY,
      recommendedGauge = "آنژیوکت صورتی ۲۰G یا آبی ۲۲G",
      optimalAngleMin = 10f,
      optimalAngleMax = 25f,
      targetDepthMm = 1.8f,
      clinicalTipFa = "زاویه ورود را کم نگه دارید (۱۵ درجه) چون ورید پشت دست سطحی است و سریع پاره می‌شود.",
    ),
    IvTargetSite(
      id = "iv_dorsal_metacarpal",
      veinId = "dorsal_metacarpal_index",
      titleFa = "نقطه سرم متاکارپال پشتی",
      subtitleFa = "مناسب رگ‌های ظریف و پدریاتیک",
      position3D = Vec3(-0.11f, 0.43f, -0.19f),
      suitability = IvSuitability.SECONDARY,
      recommendedGauge = "آنژیوکت آبی ۲۲G یا زرد ۲۴G",
      optimalAngleMin = 10f,
      optimalAngleMax = 22f,
      targetDepthMm = 1.5f,
      clinicalTipFa = "پس از مشاهده خون در محفظه، زاویه را به ۵ درجه کاهش داده و کاتتر پلاستیکی را هدایت کنید.",
    ),
    IvTargetSite(
      id = "iv_basilic_caution",
      veinId = "basilic",
      titleFa = "نقطه احتیاط ورید بازیلیک",
      subtitleFa = "نیاز به دقت بالا (مجاورت عصب و شریان)",
      position3D = Vec3(0.25f, -0.55f, 0.15f),
      suitability = IvSuitability.CAUTION,
      recommendedGauge = "آنژیوکت ۲۰G – ۲۲G",
      optimalAngleMin = 15f,
      optimalAngleMax = 25f,
      targetDepthMm = 3.4f,
      clinicalTipFa = "به دلیل حرکت رگ زیر پوست، تثبیت دستی ضروری است؛ مراقب ورود بیش از حد عمیق باشید.",
    ),
    IvTargetSite(
      id = "iv_radial_avoid",
      veinId = "radial_artery",
      titleFa = "منطقه ممنوعه سرم (شریان رادیال)",
      subtitleFa = "هشدار بالینی: نبض شریانی",
      position3D = Vec3(-0.15f, -0.10f, 0.09f),
      suitability = IvSuitability.AVOID,
      recommendedGauge = "اتصال سرم ممنوع",
      optimalAngleMin = 0f,
      optimalAngleMax = 0f,
      targetDepthMm = 5.5f,
      clinicalTipFa = "هرگز برای تزریق وریدی یا سرم به عروق نبض‌دار سمت رادیال مچ دست وارد نشوید.",
    ),
  )

  private fun generateMuscleFibers(
    center: Vec3,
    halfWidth: Float,
    halfLen: Float,
    skewX: Float,
  ): List<List<Vec3>> {
    val lines = mutableListOf<List<Vec3>>()
    val count = 5
    for (i in 0 until count) {
      val t = (i.toFloat() / (count - 1)) * 2f - 1f
      val xOff = t * halfWidth
      val zSign = if (center.z >= 0f) 1f else -1f
      val zCurve = cos(t * 1.2f) * 0.025f * zSign
      val pts = (0..6).map { step ->
        val s = (step / 6f) * 2f - 1f
        val spindle = 1f - 0.55f * s * s
        Vec3(
          x = center.x + xOff * spindle + s * skewX,
          y = center.y + s * halfLen,
          z = center.z + zCurve + sin(s * 1.57f) * 0.008f * zSign,
        )
      }
      lines.add(pts)
    }
    return lines
  }
}
