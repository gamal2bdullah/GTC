package com.gamaltankcalc.core.geometry

import com.gamaltankcalc.core.common.BilingualText
import com.gamaltankcalc.core.common.FeatureMaturityStatus
import com.gamaltankcalc.core.common.VersionMetadata
import com.gamaltankcalc.core.units.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class GeometryPriority { P0, P1, P2, P3 }

@Serializable
enum class TankGeometryFamilyId(
    val priority: GeometryPriority,
    val maturity: FeatureMaturityStatus,
    val releaseTarget: String
) {
    HORIZONTAL_CYLINDER_FLAT(GeometryPriority.P0, FeatureMaturityStatus.IMPLEMENTED_AND_VALIDATED, "4.0.0"),
    CYLINDER_WITH_END_CAPS(GeometryPriority.P0, FeatureMaturityStatus.IMPLEMENTED_AND_VALIDATED, "4.0.0"),
    VERTICAL_CYLINDER(GeometryPriority.P0, FeatureMaturityStatus.IMPLEMENTED_AND_VALIDATED, "4.0.0"),
    TORISPHERICAL_CYLINDER(GeometryPriority.P1, FeatureMaturityStatus.IMPLEMENTED_AND_VALIDATED, "4.0.0"),
    SPHERICAL_TANK(GeometryPriority.P1, FeatureMaturityStatus.IMPLEMENTED_AND_VALIDATED, "4.0.0"),
    RECTANGULAR_TANK(GeometryPriority.P1, FeatureMaturityStatus.IMPLEMENTED_AND_VALIDATED, "4.0.0"),
    CAPSULE_TANK(GeometryPriority.P1, FeatureMaturityStatus.IMPLEMENTED_AND_VALIDATED, "4.0.0"),
    OVAL_ELLIPTICAL_TANK(GeometryPriority.P1, FeatureMaturityStatus.IMPLEMENTED_AND_VALIDATED, "4.0.0"),
    OVAL_STADIUM_TANK(GeometryPriority.P1, FeatureMaturityStatus.IMPLEMENTED_AND_VALIDATED, "4.0.0"),
    VERTICAL_CONE_BOTTOM_TANK(GeometryPriority.P2, FeatureMaturityStatus.IMPLEMENTED_AND_VALIDATED, "4.0.0"),
    STEPPED_DIAMETER_TANK(GeometryPriority.P2, FeatureMaturityStatus.PLANNED_FOR_LATER_4X, "4.1.0"),
    MULTI_COMPARTMENT_TANK(GeometryPriority.P2, FeatureMaturityStatus.PLANNED_FOR_LATER_4X, "4.1.0"),
    CUSTOM_AXISYMMETRIC_TANK(GeometryPriority.P2, FeatureMaturityStatus.PLANNED_FOR_LATER_4X, "4.2.0"),
    IRREGULAR_SURVEY_TANK(GeometryPriority.P3, FeatureMaturityStatus.UNSUPPORTED, "4.3.0+")
}

@Serializable
enum class TankOrientation(val labelEn: String, val labelAr: String) {
    HORIZONTAL("Horizontal (0°)", "أفقي (0°)"),
    VERTICAL("Vertical (90°)", "رأسي / عمودي (90°)"),
    INCLINED("Inclined / Tilted", "مائل بزاوية محددة")
}

@Serializable
enum class DimensionBasis(val labelEn: String, val labelAr: String) {
    INTERNAL("Internal Dimensions (ID)", "الأبعاد الداخلية الصافية (ID)"),
    EXTERNAL("External Dimensions (OD - 2t)", "الأبعاد الخارجية الكلية (OD)")
}

@Serializable
enum class EllipsoidalPreset(val labelEn: String, val labelAr: String) {
    TWO_TO_ONE("Standard 2:1 Ellipsoidal (h = D/4)", "إهليلجي قياسي 2:1 (العمق = القطر/4)"),
    CUSTOM_SEMI_AXIS("Custom Axial Depth (h)", "عمق محوري مخصص (h)")
}

@Serializable
enum class SphericalSegmentParamMode(val labelEn: String, val labelAr: String) {
    BY_CAP_DEPTH("By Cap Axial Depth h (0 < h ≤ R)", "بدلالة عمق القبة المحوري h"),
    BY_CROWN_RADIUS("By Sphere Crown Radius Rs (Rs ≥ R)", "بدلالة نصف قطر تكور الكرة Rs")
}

@Serializable
enum class TorisphericalPreset(
    val labelEn: String,
    val labelAr: String,
    val crownOverDiameter: Double?,
    val knuckleOverDiameter: Double?
) {
    ASME_FD("ASME Flanged & Dished (Rc = D, rk = 0.06D)", "ASME مقعر ومشفه (Rc=D, rk=0.06D)", 1.0, 0.06),
    DIN_28011_KLOEPPER("DIN 28011 Klöpper (Rc = D, rk = 0.10D)", "DIN 28011 كلوبر (Rc=D, rk=0.10D)", 1.0, 0.10),
    DIN_28013_KORBBOGEN("DIN 28013 Korbbogen (Rc = 0.8D, rk = 0.154D)", "DIN 28013 كوربوغن (Rc=0.8D, rk=0.154D)", 0.8, 0.154),
    CUSTOM("Custom Crown & Knuckle (Rc, rk, Lsf)", "تقعر وحافة مخصصة (Rc, rk, Lsf)", null, null)
}

@Serializable
sealed interface HeadProfile {
    @Serializable
    @SerialName("flat")
    data object Flat : HeadProfile

    @Serializable
    @SerialName("hemispherical")
    data object Hemispherical : HeadProfile

    @Serializable
    @SerialName("ellipsoidal")
    data class Ellipsoidal(
        val preset: EllipsoidalPreset = EllipsoidalPreset.TWO_TO_ONE,
        val customSemiAxisDepth: EnteredLength? = null
    ) : HeadProfile

    @Serializable
    @SerialName("spherical_segment")
    data class SphericalSegment(
        val paramMode: SphericalSegmentParamMode = SphericalSegmentParamMode.BY_CAP_DEPTH,
        val parameter: EnteredLength
    ) : HeadProfile

    @Serializable
    @SerialName("torispherical")
    data class Torispherical(
        val preset: TorisphericalPreset = TorisphericalPreset.DIN_28011_KLOEPPER,
        val customCrownRadius: EnteredLength? = null,
        val customKnuckleRadius: EnteredLength? = null,
        val straightFlange: EnteredLength = EnteredLength(0.0, LengthUnit.MILLIMETER)
    ) : HeadProfile

    @Serializable
    @SerialName("conical")
    data class Conical(
        val axialLength: EnteredLength,
        val truncationRadius: EnteredLength = EnteredLength(0.0, LengthUnit.METER)
    ) : HeadProfile
}

@Serializable
enum class OvalCrossSectionShape(val labelEn: String, val labelAr: String) {
    TRUE_ELLIPSE("True Elliptical Cross-Section", "مقطع عرضي إهليلجي حقيقي"),
    STADIUM_OBROUND("Obround / Stadium (Flat Sides + Semicircles)", "مقطع ملعب / مستطيل بنهايتين نصف دائريتين")
}

@Serializable
enum class SensorAxisMode(val labelEn: String, val labelAr: String) {
    WORLD_VERTICAL("World Vertical Plumb / Radar (+Yw)", "رأسي مطلق باتجاه الجاذبية (+Yw)"),
    TANK_TRANSVERSE_Y("Perpendicular to Shell (+yt)", "عمودي على جدار الأسطوانة (+yt)"),
    TANK_LONGITUDINAL_X("Along Tank Longitudinal Axis (+xt)", "على امتداد المحور الطولي للخزان (+xt)")
}

@Serializable
data class SensorConfigurationSpec(
    val enabled: Boolean = false,
    val axisMode: SensorAxisMode = SensorAxisMode.WORLD_VERTICAL,
    val positionX: EnteredLength = EnteredLength(0.0, LengthUnit.METER),
    val positionY: EnteredLength = EnteredLength(0.0, LengthUnit.METER),
    val positionZ: EnteredLength = EnteredLength(0.0, LengthUnit.METER),
    val zeroOffset: EnteredLength = EnteredLength(0.0, LengthUnit.METER),
    val datumLabel: String = "Bottom Internal Datum"
)

@Serializable
data class WallAndMaterialSpec(
    val wallThickness: EnteredLength? = null,
    val materialName: String = "Carbon Steel (ASTM A36 / S235)",
    val materialDensity: EnteredDensity? = EnteredDensity(7850.0, DensityUnit.KG_PER_CUBIC_METER)
)

@Serializable
data class FluidContentSpec(
    val fluidName: String = "Diesel / Gasoil (Reference)",
    val fluidDensity: EnteredDensity? = EnteredDensity(840.0, DensityUnit.KG_PER_CUBIC_METER),
    val referenceTemperature: EnteredTemperature? = EnteredTemperature(15.0, TemperatureUnit.CELSIUS)
)

@Serializable
data class ResidualVolumeSpec(
    val deadVolume: EnteredVolume = EnteredVolume(0.0, VolumeUnit.LITER),
    val note: String = ""
)

@Serializable
sealed interface TankGeometrySpec {
    val schemaVersion: Int
    val familyId: TankGeometryFamilyId
    val dimensionBasis: DimensionBasis
    val orientation: TankOrientation
    val inclination: EnteredAngle

    @Serializable
    @SerialName("cylindrical")
    data class Cylindrical(
        override val schemaVersion: Int = VersionMetadata.GEOMETRY_SCHEMA_VERSION,
        override val familyId: TankGeometryFamilyId = TankGeometryFamilyId.HORIZONTAL_CYLINDER_FLAT,
        override val dimensionBasis: DimensionBasis = DimensionBasis.INTERNAL,
        override val orientation: TankOrientation = TankOrientation.HORIZONTAL,
        override val inclination: EnteredAngle = EnteredAngle(0.0, AngleUnit.DEGREE),
        val diameter: EnteredLength,
        val shellLength: EnteredLength,
        val leftOrBottomHead: HeadProfile = HeadProfile.Flat,
        val rightOrTopHead: HeadProfile = HeadProfile.Flat
    ) : TankGeometrySpec

    @Serializable
    @SerialName("spherical")
    data class Spherical(
        override val schemaVersion: Int = VersionMetadata.GEOMETRY_SCHEMA_VERSION,
        override val familyId: TankGeometryFamilyId = TankGeometryFamilyId.SPHERICAL_TANK,
        override val dimensionBasis: DimensionBasis = DimensionBasis.INTERNAL,
        override val orientation: TankOrientation = TankOrientation.VERTICAL,
        override val inclination: EnteredAngle = EnteredAngle(0.0, AngleUnit.DEGREE),
        val diameter: EnteredLength
    ) : TankGeometrySpec

    @Serializable
    @SerialName("rectangular")
    data class Rectangular(
        override val schemaVersion: Int = VersionMetadata.GEOMETRY_SCHEMA_VERSION,
        override val familyId: TankGeometryFamilyId = TankGeometryFamilyId.RECTANGULAR_TANK,
        override val dimensionBasis: DimensionBasis = DimensionBasis.INTERNAL,
        override val orientation: TankOrientation = TankOrientation.HORIZONTAL,
        override val inclination: EnteredAngle = EnteredAngle(0.0, AngleUnit.DEGREE),
        val length: EnteredLength,
        val width: EnteredLength,
        val height: EnteredLength
    ) : TankGeometrySpec

    @Serializable
    @SerialName("oval")
    data class Oval(
        override val schemaVersion: Int = VersionMetadata.GEOMETRY_SCHEMA_VERSION,
        override val familyId: TankGeometryFamilyId = TankGeometryFamilyId.OVAL_ELLIPTICAL_TANK,
        override val dimensionBasis: DimensionBasis = DimensionBasis.INTERNAL,
        override val orientation: TankOrientation = TankOrientation.HORIZONTAL,
        override val inclination: EnteredAngle = EnteredAngle(0.0, AngleUnit.DEGREE),
        val shape: OvalCrossSectionShape = OvalCrossSectionShape.TRUE_ELLIPSE,
        val shellLength: EnteredLength,
        val horizontalWidth: EnteredLength,
        val verticalHeight: EnteredLength
    ) : TankGeometrySpec

    @Serializable
    @SerialName("planned_unsupported")
    data class PlannedUnsupported(
        override val schemaVersion: Int = VersionMetadata.GEOMETRY_SCHEMA_VERSION,
        override val familyId: TankGeometryFamilyId,
        override val dimensionBasis: DimensionBasis = DimensionBasis.INTERNAL,
        override val orientation: TankOrientation = TankOrientation.HORIZONTAL,
        override val inclination: EnteredAngle = EnteredAngle(0.0, AngleUnit.DEGREE),
        val descriptionNote: String = ""
    ) : TankGeometrySpec
}

@Serializable
data class TankDefinition(
    val id: String,
    val projectId: String,
    val name: String,
    val tagNumber: String,
    val serviceNote: String = "",
    val geometry: TankGeometrySpec,
    val sensor: SensorConfigurationSpec = SensorConfigurationSpec(),
    val wallMaterial: WallAndMaterialSpec = WallAndMaterialSpec(),
    val fluid: FluidContentSpec = FluidContentSpec(),
    val residual: ResidualVolumeSpec = ResidualVolumeSpec(),
    val pinned: Boolean = false,
    val revisionNumber: Int = 1,
    val updatedAtEpochMillis: Long = 0L
)

data class GeometryCatalogueEntry(
    val familyId: TankGeometryFamilyId,
    val title: BilingualText,
    val summary: BilingualText,
    val datumDescription: BilingualText,
    val supportedOrientations: List<TankOrientation>,
    val defaultSpecFactory: (LengthUnit) -> TankGeometrySpec
)

object GeometryCatalogue {
    val entries: List<GeometryCatalogueEntry> = listOf(
        GeometryCatalogueEntry(
            familyId = TankGeometryFamilyId.HORIZONTAL_CYLINDER_FLAT,
            title = BilingualText(
                en = "Horizontal Circular Cylinder (Flat Ends)",
                ar = "أسطوانة دائرية أفقية (نهايات مسطحة)"
            ),
            summary = BilingualText(
                en = "Circular cylindrical shell of diameter D and length L terminated by flat circular bulkheads.",
                ar = "جسم أسطواني دائري بقطر داخلي D وطول L مع نهايتين مسطحتين متعامدتين مع المحور."
            ),
            datumDescription = BilingualText(
                en = "Level datum at lowest internal shell point (Yw = Ymin).",
                ar = "نقطة المرجع عند أدنى نقطة داخلية في قاع الجدار الأسطواني."
            ),
            supportedOrientations = listOf(TankOrientation.HORIZONTAL, TankOrientation.INCLINED, TankOrientation.VERTICAL),
            defaultSpecFactory = { u ->
                val d = if (u == LengthUnit.INCH) 72.0 else 2.0
                val l = if (u == LengthUnit.INCH) 144.0 else 5.0
                TankGeometrySpec.Cylindrical(
                    familyId = TankGeometryFamilyId.HORIZONTAL_CYLINDER_FLAT,
                    orientation = TankOrientation.HORIZONTAL,
                    diameter = EnteredLength(d, u),
                    shellLength = EnteredLength(l, u),
                    leftOrBottomHead = HeadProfile.Flat,
                    rightOrTopHead = HeadProfile.Flat
                )
            }
        ),
        GeometryCatalogueEntry(
            familyId = TankGeometryFamilyId.CYLINDER_WITH_END_CAPS,
            title = BilingualText(
                en = "Cylinder with Shaped End Caps (Left & Right)",
                ar = "أسطوانة بنهايات مشكلة مستقلة (يسرى ويمنى)"
            ),
            summary = BilingualText(
                en = "Cylindrical vessel with independently configured 2:1 Ellipsoidal, Custom Ellipsoidal, Hemispherical, Spherical-Segment, Conical, or Flat end caps.",
                ar = "خزان أسطواني مع إمكانية تحديد كل نهاية بشكل مستقل: إهليلجية، نصف كروية، قطاع كروي، مخروطية أو مسطحة."
            ),
            datumDescription = BilingualText(
                en = "Lowest internal point across cylinder and both end caps under active inclination.",
                ar = "أدنى نقطة داخلية عبر الجدار والنهايتين وفق زاوية الميل المحددة."
            ),
            supportedOrientations = listOf(TankOrientation.HORIZONTAL, TankOrientation.INCLINED, TankOrientation.VERTICAL),
            defaultSpecFactory = { u ->
                val d = if (u == LengthUnit.INCH) 72.0 else 2.4
                val l = if (u == LengthUnit.INCH) 96.0 else 6.0
                TankGeometrySpec.Cylindrical(
                    familyId = TankGeometryFamilyId.CYLINDER_WITH_END_CAPS,
                    orientation = TankOrientation.HORIZONTAL,
                    diameter = EnteredLength(d, u),
                    shellLength = EnteredLength(l, u),
                    leftOrBottomHead = HeadProfile.Ellipsoidal(EllipsoidalPreset.TWO_TO_ONE),
                    rightOrTopHead = HeadProfile.Ellipsoidal(EllipsoidalPreset.TWO_TO_ONE)
                )
            }
        ),
        GeometryCatalogueEntry(
            familyId = TankGeometryFamilyId.VERTICAL_CYLINDER,
            title = BilingualText(
                en = "Vertical Cylindrical Storage Tank",
                ar = "خزان أسطواني رأسي (عمودي)"
            ),
            summary = BilingualText(
                en = "Upright cylindrical tank with flat bottom or shaped bottom/top heads for atmospheric or process liquid storage.",
                ar = "خزان أسطواني عمودي بقاع مسطح أو مقبب وسقف مسطح أو مشكل للتخزين الصناعي والوقود."
            ),
            datumDescription = BilingualText(
                en = "Bottom internal apex/plate datum (h = 0 at lowest internal boundary).",
                ar = "قاع الخزان الداخلي الصافي (الارتفاع h = 0 عند أدنى نقطة داخلية)."
            ),
            supportedOrientations = listOf(TankOrientation.VERTICAL, TankOrientation.INCLINED),
            defaultSpecFactory = { u ->
                val d = if (u == LengthUnit.INCH) 120.0 else 4.0
                val h = if (u == LengthUnit.INCH) 240.0 else 8.0
                TankGeometrySpec.Cylindrical(
                    familyId = TankGeometryFamilyId.VERTICAL_CYLINDER,
                    orientation = TankOrientation.VERTICAL,
                    inclination = EnteredAngle(90.0, AngleUnit.DEGREE),
                    diameter = EnteredLength(d, u),
                    shellLength = EnteredLength(h, u),
                    leftOrBottomHead = HeadProfile.Flat,
                    rightOrTopHead = HeadProfile.Flat
                )
            }
        ),
        GeometryCatalogueEntry(
            familyId = TankGeometryFamilyId.TORISPHERICAL_CYLINDER,
            title = BilingualText(
                en = "Torispherical / Dished-Head Vessel (ASME / DIN)",
                ar = "وعاء أسطواني برؤوس مقعرة وحواف حلقية (ASME / DIN)"
            ),
            summary = BilingualText(
                en = "Exact parameterized crown radius (Rc), knuckle radius (rk), and straight flange (Lsf) without approximating as an ellipse.",
                ar = "تمثيل هندسي دقيق لنصف قطر التاج (Rc) ونصف قطر الحافة (rk) والشفة المستقيمة (Lsf) دون تقريب إهليلجي صامت."
            ),
            datumDescription = BilingualText(
                en = "Lowest internal point of shell, straight flange, knuckle, or crown.",
                ar = "أدنى نقطة داخلية عبر الأسطوانة أو الشفة أو التقعر."
            ),
            supportedOrientations = listOf(TankOrientation.HORIZONTAL, TankOrientation.VERTICAL, TankOrientation.INCLINED),
            defaultSpecFactory = { u ->
                val d = if (u == LengthUnit.INCH) 80.0 else 2.2
                val l = if (u == LengthUnit.INCH) 160.0 else 5.5
                TankGeometrySpec.Cylindrical(
                    familyId = TankGeometryFamilyId.TORISPHERICAL_CYLINDER,
                    orientation = TankOrientation.HORIZONTAL,
                    diameter = EnteredLength(d, u),
                    shellLength = EnteredLength(l, u),
                    leftOrBottomHead = HeadProfile.Torispherical(TorisphericalPreset.DIN_28011_KLOEPPER),
                    rightOrTopHead = HeadProfile.Torispherical(TorisphericalPreset.DIN_28011_KLOEPPER)
                )
            }
        ),
        GeometryCatalogueEntry(
            familyId = TankGeometryFamilyId.SPHERICAL_TANK,
            title = BilingualText(
                en = "Spherical Storage Tank (Sphere)",
                ar = "خزان كروي كامل"
            ),
            summary = BilingualText(
                en = "Exact closed-form spherical cap capacity, wetted zone area, free-surface circle area, and shell mass.",
                ar = "حساب تحليلي تام لحجم القبة الكروية والمساحة المبللة ومساحة السطح الحر وكتلة الجدار."
            ),
            datumDescription = BilingualText(
                en = "South pole internal bottom (Yw = -R).",
                ar = "القطب السفلي الداخلي للكرة (Yw = -R)."
            ),
            supportedOrientations = listOf(TankOrientation.VERTICAL, TankOrientation.HORIZONTAL, TankOrientation.INCLINED),
            defaultSpecFactory = { u ->
                val d = if (u == LengthUnit.INCH) 120.0 else 6.0
                TankGeometrySpec.Spherical(diameter = EnteredLength(d, u))
            }
        ),
        GeometryCatalogueEntry(
            familyId = TankGeometryFamilyId.RECTANGULAR_TANK,
            title = BilingualText(
                en = "Rectangular / Square Prism Tank",
                ar = "خزان مستطيل / متوازي مستطيلات"
            ),
            summary = BilingualText(
                en = "Flat-walled rectangular box tank of internal Length L, Width W, and Height H, supporting level and longitudinal pitch.",
                ar = "خزان صندوقي مستطيل أو مربع بطول L وعرض W وارتفاع H مع دعم الميل الطولي."
            ),
            datumDescription = BilingualText(
                en = "Lowest internal floor edge/plane.",
                ar = "أدنى حافة أو مستوى داخلي لأرضية الخزان."
            ),
            supportedOrientations = listOf(TankOrientation.HORIZONTAL, TankOrientation.INCLINED),
            defaultSpecFactory = { u ->
                val l = if (u == LengthUnit.INCH) 120.0 else 4.0
                val w = if (u == LengthUnit.INCH) 60.0 else 2.0
                val h = if (u == LengthUnit.INCH) 60.0 else 2.0
                TankGeometrySpec.Rectangular(
                    length = EnteredLength(l, u),
                    width = EnteredLength(w, u),
                    height = EnteredLength(h, u)
                )
            }
        ),
        GeometryCatalogueEntry(
            familyId = TankGeometryFamilyId.CAPSULE_TANK,
            title = BilingualText(
                en = "Capsule Tank (Cylinder + Hemispherical Ends)",
                ar = "خزان كبسولي (أسطوانة + نهايتين نصف كرويتين)"
            ),
            summary = BilingualText(
                en = "Circular cylinder of diameter D and straight shell length L joined tangentially to two exact hemispheres of radius R = D/2.",
                ar = "أسطوانة دائرية بقطر D وطول مستقيم L متصلة مماسياً بنصفي كرة متماثلين بنصف قطر R = D/2."
            ),
            datumDescription = BilingualText(
                en = "Lowest internal point of capsule envelope.",
                ar = "أدنى نقطة داخلية في غلاف الخزان الكبسولي."
            ),
            supportedOrientations = listOf(TankOrientation.HORIZONTAL, TankOrientation.VERTICAL, TankOrientation.INCLINED),
            defaultSpecFactory = { u ->
                val d = if (u == LengthUnit.INCH) 60.0 else 2.0
                val l = if (u == LengthUnit.INCH) 120.0 else 4.0
                TankGeometrySpec.Cylindrical(
                    familyId = TankGeometryFamilyId.CAPSULE_TANK,
                    orientation = TankOrientation.HORIZONTAL,
                    diameter = EnteredLength(d, u),
                    shellLength = EnteredLength(l, u),
                    leftOrBottomHead = HeadProfile.Hemispherical,
                    rightOrTopHead = HeadProfile.Hemispherical
                )
            }
        ),
        GeometryCatalogueEntry(
            familyId = TankGeometryFamilyId.OVAL_ELLIPTICAL_TANK,
            title = BilingualText(
                en = "Elliptical Cross-Section Tank",
                ar = "خزان ذو مقطع عرضي إهليلجي"
            ),
            summary = BilingualText(
                en = "Horizontal/tilted tank with true elliptical cross-section (width W = 2a, height H = 2b) and flat ends, with exact arc-length wetted perimeter.",
                ar = "خزان بمقطع عرضي إهليلجي حقيقي (العرض W = 2a والارتفاع H = 2b) وحساب تكاملي دقيق للمحيط المبلل."
            ),
            datumDescription = BilingualText(
                en = "Lowest internal point of elliptical shell.",
                ar = "أدنى نقطة داخلية للمقطع الإهليلجي."
            ),
            supportedOrientations = listOf(TankOrientation.HORIZONTAL, TankOrientation.INCLINED, TankOrientation.VERTICAL),
            defaultSpecFactory = { u ->
                val l = if (u == LengthUnit.INCH) 96.0 else 3.5
                val w = if (u == LengthUnit.INCH) 60.0 else 2.2
                val h = if (u == LengthUnit.INCH) 40.0 else 1.4
                TankGeometrySpec.Oval(
                    familyId = TankGeometryFamilyId.OVAL_ELLIPTICAL_TANK,
                    shape = OvalCrossSectionShape.TRUE_ELLIPSE,
                    shellLength = EnteredLength(l, u),
                    horizontalWidth = EnteredLength(w, u),
                    verticalHeight = EnteredLength(h, u)
                )
            }
        ),
        GeometryCatalogueEntry(
            familyId = TankGeometryFamilyId.OVAL_STADIUM_TANK,
            title = BilingualText(
                en = "Obround / Stadium Fuel Tank",
                ar = "خزان وقود بيضوي مستقيم الجوانب (Stadium)"
            ),
            summary = BilingualText(
                en = "Cross-section formed by two semicircles joined by straight parallel sides (horizontal or vertical obround).",
                ar = "مقطع مكون من نصفي دائرة متصلين بجانبين مستقيمين متوازيين شائع في خزانات الوقود والزيوت."
            ),
            datumDescription = BilingualText(
                en = "Lowest internal point of stadium cross-section.",
                ar = "أدنى نقطة داخلية في قاع المقطع البيضوي."
            ),
            supportedOrientations = listOf(TankOrientation.HORIZONTAL, TankOrientation.INCLINED, TankOrientation.VERTICAL),
            defaultSpecFactory = { u ->
                val l = if (u == LengthUnit.INCH) 72.0 else 2.5
                val w = if (u == LengthUnit.INCH) 44.0 else 1.8
                val h = if (u == LengthUnit.INCH) 28.0 else 1.1
                TankGeometrySpec.Oval(
                    familyId = TankGeometryFamilyId.OVAL_STADIUM_TANK,
                    shape = OvalCrossSectionShape.STADIUM_OBROUND,
                    shellLength = EnteredLength(l, u),
                    horizontalWidth = EnteredLength(w, u),
                    verticalHeight = EnteredLength(h, u)
                )
            }
        ),
        GeometryCatalogueEntry(
            familyId = TankGeometryFamilyId.VERTICAL_CONE_BOTTOM_TANK,
            title = BilingualText(
                en = "Vertical Cylinder with Conical / Frustum Hopper",
                ar = "خزان أسطواني رأسي بقاع مخروطي / قمعي"
            ),
            summary = BilingualText(
                en = "Vertical cylindrical shell joined continuously to a conical or truncated-frustum bottom hopper and flat/conical top.",
                ar = "جسم أسطواني رأسي متصل باستمرارية بقاع مخروطي كامل أو ناقص لتصريف السوائل والرواسب."
            ),
            datumDescription = BilingualText(
                en = "Cone apex or lower frustum outlet plane (h = 0).",
                ar = "قمة المخروط السفلية أو فتحة التصريف الدنيا (h = 0)."
            ),
            supportedOrientations = listOf(TankOrientation.VERTICAL, TankOrientation.INCLINED),
            defaultSpecFactory = { u ->
                val d = if (u == LengthUnit.INCH) 96.0 else 3.0
                val h = if (u == LengthUnit.INCH) 144.0 else 4.5
                val hc = if (u == LengthUnit.INCH) 36.0 else 1.2
                TankGeometrySpec.Cylindrical(
                    familyId = TankGeometryFamilyId.VERTICAL_CONE_BOTTOM_TANK,
                    orientation = TankOrientation.VERTICAL,
                    inclination = EnteredAngle(90.0, AngleUnit.DEGREE),
                    diameter = EnteredLength(d, u),
                    shellLength = EnteredLength(h, u),
                    leftOrBottomHead = HeadProfile.Conical(
                        axialLength = EnteredLength(hc, u),
                        truncationRadius = EnteredLength(0.0, u)
                    ),
                    rightOrTopHead = HeadProfile.Flat
                )
            }
        ),
        GeometryCatalogueEntry(
            familyId = TankGeometryFamilyId.STEPPED_DIAMETER_TANK,
            title = BilingualText(
                en = "Stepped-Diameter Multi-Section Tank",
                ar = "خزان متدرج الأقطار متعدد المقاطع"
            ),
            summary = BilingualText(
                en = "Roadmap v4.1: Connected axial cylinder/frustum courses with varying nominal diameters. Disabled in V4.0.0 baseline.",
                ar = "خارطة طريق الإصدار 4.1: مقاطع محورية متصلة بأقطار متدرجة. غير مفعل في الإصدار الأساسي 4.0.0."
            ),
            datumDescription = BilingualText(en = "Planned for v4.1", ar = "مجدول للإصدار 4.1"),
            supportedOrientations = emptyList(),
            defaultSpecFactory = { TankGeometrySpec.PlannedUnsupported(familyId = TankGeometryFamilyId.STEPPED_DIAMETER_TANK) }
        ),
        GeometryCatalogueEntry(
            familyId = TankGeometryFamilyId.MULTI_COMPARTMENT_TANK,
            title = BilingualText(
                en = "Multi-Compartment Shared-Shell Tank",
                ar = "خزان متعدد الحجرات والفواصل الداخلية"
            ),
            summary = BilingualText(
                en = "Roadmap v4.1: Partitioned road/storage vessel with flat or dished internal bulkheads. Disabled in V4.0.0 baseline.",
                ar = "خارطة طريق الإصدار 4.1: خزان مقسم بحواجز داخلية مستقلة. غير مفعل في الإصدار الأساسي 4.0.0."
            ),
            datumDescription = BilingualText(en = "Planned for v4.1", ar = "مجدول للإصدار 4.1"),
            supportedOrientations = emptyList(),
            defaultSpecFactory = { TankGeometrySpec.PlannedUnsupported(familyId = TankGeometryFamilyId.MULTI_COMPARTMENT_TANK) }
        ),
        GeometryCatalogueEntry(
            familyId = TankGeometryFamilyId.CUSTOM_AXISYMMETRIC_TANK,
            title = BilingualText(
                en = "Custom Axisymmetric Profile Tank",
                ar = "خزان بملف محوري مخصص (جدول أنصاف أقطار)"
            ),
            summary = BilingualText(
                en = "Roadmap v4.2: User-supplied (x_i, r_i) profile stations with monotonic spline/linear validation.",
                ar = "خارطة طريق الإصدار 4.2: إدخال نقاط نصف القطر على طول المحور مع تحقق الاستمرارية."
            ),
            datumDescription = BilingualText(en = "Planned for v4.2", ar = "مجدول للإصدار 4.2"),
            supportedOrientations = emptyList(),
            defaultSpecFactory = { TankGeometrySpec.PlannedUnsupported(familyId = TankGeometryFamilyId.CUSTOM_AXISYMMETRIC_TANK) }
        ),
        GeometryCatalogueEntry(
            familyId = TankGeometryFamilyId.IRREGULAR_SURVEY_TANK,
            title = BilingualText(
                en = "Custom Non-Axisymmetric / Irregular Survey Geometry",
                ar = "خزان غير متماثل / هندسة مسح ميداني غير منتظمة"
            ),
            summary = BilingualText(
                en = "Roadmap v4.3+: 3D laser/strapping point-cloud survey integration. Unsupported in V4.0.0.",
                ar = "خارطة طريق الإصدار 4.3+: تكامل بيانات المسح ثلاثي الأبعاد للخزانات غير المنتظمة. غير مدعوم حالياً."
            ),
            datumDescription = BilingualText(en = "Unsupported in 4.0.0", ar = "غير مدعوم في الإصدار 4.0.0"),
            supportedOrientations = emptyList(),
            defaultSpecFactory = { TankGeometrySpec.PlannedUnsupported(familyId = TankGeometryFamilyId.IRREGULAR_SURVEY_TANK) }
        )
    )

    fun byFamily(id: TankGeometryFamilyId): GeometryCatalogueEntry =
        entries.first { it.familyId == id }
}
