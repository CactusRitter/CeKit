package com.ce.kit.log

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLogTest {
    @Test fun addressesDoNotStayInTheLog() {
        assertEquals("550 <…@x.com>: unknown, …@mail.y.org", AppLog.withoutAddresses("550 <ana.lopez+1@x.com>: unknown, José_2@mail.y.org"))
        assertEquals("Unable to resolve host \"gmail.googleapis.com\"", AppLog.withoutAddresses("Unable to resolve host \"gmail.googleapis.com\""))
    }

    private class JSONTrouble(message: String) : Exception(message)
    private class MissingFieldSerializationException(message: String) : IllegalArgumentException(message)

    @Test fun errorsThatQuoteWhatTheyReadKeepOnlyTheirType() {
        assertEquals("JSONTrouble", AppLog.describe(JSONTrouble("Value Dear Ana of type String")))
        assertEquals("MissingFieldSerializationException", AppLog.describe(MissingFieldSerializationException("JSON input: {secret}")))
        assertEquals("IOException: HTTP 500", AppLog.describe(java.io.IOException("HTTP 500")))
    }
}
