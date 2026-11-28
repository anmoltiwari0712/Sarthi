package `in`.sarthi.guide

import org.junit.Assert.*
import org.junit.Test

class RecoveryTest {
    @Test fun remindersWaitThenStop() {
        val timer = Reminders()
        timer.reset(100)
        assertEquals(listOf(0,1,0,2,0,0),listOf(30099L,30100L,75099L,75100L,90100L,600100L).map(timer::next))
        timer.reset(610000)
        assertEquals(0,timer.next(610001))
    }
    @Test fun choicesAcceptOrdinalOrUniqueLabel() {
        val labels = listOf("Sound","Display")
        for (answer in listOf("number two","the second one","Display","2","नंबर दो","दूसरा विकल्प।","இரண்டாவது"))
            assertEquals(1,choiceIndex(answer,labels))
        assertNull(choiceIndex("third",labels))
        assertNull(choiceIndex("Display",listOf("Display","Display")))
    }
}
