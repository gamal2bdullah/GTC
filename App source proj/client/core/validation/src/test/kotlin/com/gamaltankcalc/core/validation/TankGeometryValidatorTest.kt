package com.gamaltankcalc.core.validation

import com.gamaltankcalc.core.geometry.*
import com.gamaltankcalc.core.units.*
import org.junit.Assert.*
import org.junit.Test

class TankGeometryValidatorTest {

    @Test
    fun `rejects external basis without wall thickness and inverted wall thickness`() {
        val baseSpec = TankGeometrySpec.Cylindrical(
            dimensionBasis = DimensionBasis.EXTERNAL,
            diameter = EnteredLength(1.0, LengthUnit.METER),
            shellLength = EnteredLength(2.0, LengthUnit.METER)
        )
        val missingWall = TankDefinition(
            id = "t1",
            projectId = "p1",
            name = "Test",
            tagNumber = "T-1",
            geometry = baseSpec,
            wallMaterial = WallAndMaterialSpec(wallThickness = null)
        )
        val res1 = TankGeometryValidator.validateTankDefinition(missingWall)
        assertFalse(res1.isValid)
        assertTrue(res1.errors.any { it.code == "EXTERNAL_BASIS_REQUIRES_THICKNESS" })

        val invertedWall = missingWall.copy(
            wallMaterial = WallAndMaterialSpec(wallThickness = EnteredLength(600.0, LengthUnit.MILLIMETER))
        )
        val res2 = TankGeometryValidator.validateTankDefinition(invertedWall)
        assertFalse(res2.isValid)
        assertTrue(res2.errors.any { it.code == "WALL_THICKNESS_INVERTS_GEOMETRY" })
    }

    @Test
    fun `rejects invalid sensor axis combinations at extreme orientations`() {
        val horizTank = TankDefinition(
            id = "t2",
            projectId = "p1",
            name = "Horiz",
            tagNumber = "T-2",
            geometry = TankGeometrySpec.Cylindrical(
                orientation = TankOrientation.HORIZONTAL,
                diameter = EnteredLength(2.0, LengthUnit.METER),
                shellLength = EnteredLength(4.0, LengthUnit.METER)
            ),
            sensor = SensorConfigurationSpec(
                enabled = true,
                axisMode = SensorAxisMode.TANK_LONGITUDINAL_X
            )
        )
        val res = TankGeometryValidator.validateTankDefinition(horizTank)
        assertFalse(res.isValid)
        assertTrue(res.errors.any { it.code == "UNSUPPORTED_SENSOR_AXIS_NEAR_HORIZONTAL" })
    }
}
