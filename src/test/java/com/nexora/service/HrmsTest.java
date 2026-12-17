package com.nexora.service;

import com.nexora.model.User;
import com.nexora.util.Fields;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class HrmsTest {
    private Access portal(String role,String... grants) {
        User user=new User();
        user.setRole(role);
        return new Access(user,Set.of(grants));
    }

    @Test void legacyEmployeesHaveTheSameScope() {
        for (String role : List.of("USER","EMPLOYEE")) {
            Access a=portal(role,"clock","profile","apply");
            assertEquals("EMPLOYEE",a.user().getPortal());
            assertTrue(a.allows("/attendance",true));
            assertTrue(a.allows("/leave",true));
            for (String path:List.of("/users","/employees","/audit","/permissions","/reports","/organization")) {
                assertFalse(a.allows(path,false));
                assertFalse(a.allows(path,true));
            }
        }
    }

    @Test void revokedGrantsLeaveReadOnlyHistory() {
        Access a=portal("EMPLOYEE");
        assertTrue(a.allows("/attendance",false));
        assertTrue(a.allows("/leave",false));
        assertFalse(a.allows("/leave",true));
        assertFalse(a.allows("/attendance",true));
        assertFalse(a.allows("/settings/profile",true));
        assertTrue(a.allows("/settings/password",true));
    }

    @Test void hrCannotAdministerRoles() {
        Access a=portal("HR","people","review");
        assertTrue(a.allows("/employees/edit",true));
        assertTrue(a.allows("/leave",true));
        assertFalse(a.allows("/users/edit",true));
        assertFalse(a.allows("/permissions",true));
        assertFalse(a.allows("/reports",false));
        assertFalse(a.allows("/unknown",false));
    }

    @Test void adminOnlyObservesTime() {
        Access a=portal("ADMIN");
        assertTrue(a.allows("/attendance",false));
        assertFalse(a.allows("/attendance",true));
        assertTrue(a.allows("/permissions",true));
    }

    @Test void inclusiveCalendarDays() {
        var today=LocalDate.of(2028,2,28);
        assertEquals(3,Leave.days(today,LocalDate.of(2028,3,1),today));
        assertEquals(1,Leave.days(today,today,today));
        assertThrows(IllegalArgumentException.class,()->Leave.days(today.minusDays(1),today,today));
        assertThrows(IllegalArgumentException.class,()->Leave.days(today.plusDays(1),today,today));
    }

    @Test void fieldValidation() {
        Fields values=new Fields(Map.of("id",new String[]{"1","2"},"date",new String[]{"2026-02-29"}));
        assertThrows(IllegalArgumentException.class,()->values.id("id"));
        assertThrows(IllegalArgumentException.class,()->values.date("date"));
        assertNull(values.optionalId("manager"));
    }

    @Test void csvEscapesFormulasAndQuotes() {
        assertEquals("\"'=1+1\"",Reports.cell("  =1+1"));
        assertEquals("\"a\"\"b\"",Reports.cell("a\"b"));
    }
}
