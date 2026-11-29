package pl.polslhub

import pl.polslhub.config.UsosBuildConfig
import pl.polslhub.model.ChangeKind
import pl.polslhub.model.MoodleAssignmentSource
import pl.polslhub.model.PlanKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class DomainModelsTest {

    @Test
    fun buildConfigIsAccessibleAndEnumRoundTripsWork() {
        assertNotNull(UsosBuildConfig.CONSUMER_KEY)
        assertNotNull(UsosBuildConfig.CONSUMER_SECRET)
        assertEquals(PlanKind.LECTURER, PlanKind.fromDb("lecturer"))
        assertEquals(ChangeKind.ROOM, ChangeKind.fromDb("room"))
        assertEquals(MoodleAssignmentSource.ASSIGN, MoodleAssignmentSource.fromDb("assign"))
    }
}
