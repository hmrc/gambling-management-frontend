/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package controllers.addresslookup

import base.SpecBase
import forms.businessdetails.ChangeFaxNumberFormProvider
import models.addresslookup.AddressFromLookup
import models.{BusinessDetails, NormalMode, UserAnswers}
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.when
import org.scalatestplus.mockito.MockitoSugar
import play.api.inject.bind
import play.api.mvc.Call
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import views.html.businessdetails.ChangeFaxNumberView
import org.jsoup.Jsoup
import pages.BusinessDetailsPage
import pages.addresslookup.AddressFromLookupPage
import pages.businessdetails.ChangeFaxNumberPage
import play.api.data.Form

import scala.concurrent.Future

class CheckFormattingInterrupterControllerSpec extends SpecBase with MockitoSugar {

  def onwardRoute = Call("GET", "/foo")

  val formProvider       = new ChangeFaxNumberFormProvider()
  val form: Form[String] = formProvider()

  lazy val checkFormattingInterrupterRoute: String =
    controllers.addresslookup.routes.CheckFormattingInterrupterController.onPageLoad().url

  // TODO: READ THIS https://confluence.tools.tax.service.gov.uk/spaces/RBD/pages/1456275656/Agent+Address+Lookup+incompatibilities%C2%A0

  "CheckFormattingInterrupterController onPageLoad - silent modifications" - {

    "Must submit to Chris and redirect for a GET when UK address has the country removed" in {

      // TODO: loop through these country codes GB, IM, GG and JY
      val ukAddressForReFormatting                 = AddressFromLookup(
        "1 Old Street",
        Some("London"),
        None,
        None,
        Some("ZZ1 1ZZ"),
        Some("REPLACE WITH LOOP VARIABLE")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, ukAddressForReFormatting)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        /* TODO : Remove country when GB, IM, GG and JY country codes are used or if UKMode = true on the config of lookup

        country code is removed, AND submit to CHris (DTR-10597), AND redirected to BD-BA-CNF - Change business address confirmation  DTR-10190

        Check country is removed from address

        Check Chris was called

        redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
         */
      }
    }

    "Must submit to Chris and redirect for a GET when UK address has Isle of Man in Town or city " in {

      val ukAddressForReFormatting                 =
        AddressFromLookup("1 Old Street", Some("Castletown"), None, Some("Isle of Man"), Some("IM9 1ZZ"), Some("UK"))
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, ukAddressForReFormatting)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        /* TODO : This is because a UK postcode (or input of e.g. Isle of Man into Town or city) is enough context for users to understand that this is a UK address.

        country code is removed, AND submit to CHris (DTR-10597), AND redirected to BD-BA-CNF - Change business address confirmation  DTR-10190

        Check country is removed from address

        Check Chris was called

        redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
         */
      }
    }

    "Must submit to Chris and redirect for a GET when non-UK address is sanitised of special characters" in {

      val nonUkAddressForSanitisation              = AddressFromLookup(
        "1 Old Street",
        Some("Paris1"),
        Some("[Paris2]"),
        Some("Paris3"),
        Some("(012345)"),
        Some("FR")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, nonUkAddressForSanitisation)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        /* TODO : S2   Unexpected special characters
        brackets []() are removed from address, AND submit to CHris (DTR-10597), AND redirected to BD-BA-CNF - Change business address confirmation  DTR-10190

        Check brackets [] are removed from line3
        Check brackets () are removed from postcode

        Check Chris was called

        redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
         */
      }
    }

    "Must submit to Chris and redirect for a GET when non-UK address has Special characters in country names removed" in {
      // TODO: currently only country CODE is returned, so this might not be needed unless we convert code to description with a ISO lookup
      val nonUkAddressForSanitisation              = AddressFromLookup(
        "1 Old Street",
        Some("Paris1"),
        Some("[Paris2]"),
        Some("Paris3"),
        Some("(012345)"),
        Some("Cocos (Keeling) Islands (the)")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, nonUkAddressForSanitisation)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        /* TODO : S3   Special characters in country names
        Data would be sanitised of the invalid characters silently. Anything with (the) should just remove the whole string of "(the)"

        AND submit to CHris (DTR-10597), AND redirected to BD-BA-CNF - Change business address confirmation  DTR-10190

        Check country is changed to  "Cocos Keeling Islands"

        Check Chris was called

        redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
         */
      }
    }

    "Must submit to Chris and redirect for a GET when UK address is Truncated" in {

      val ukAddressForTruncating                   = AddressFromLookup(
        "1 ABCDEFGHIJKLMNOPQRSTUVWXYZ Street ",
        Some("LINE2-ABCDEFGHIJKLMNOPQRSTUVWXYZ"),
        Some("LINE3-ABCDEFGHIJKLMNOPQRSTUVWXYZ"),
        Some("LINE4-ABCDEFGHIJKLMNOPQRSTUVWXYZ"),
        Some("ZZ1 1ZZ"),
        Some("UK")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, ukAddressForTruncating)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        /* TODO : T2 & T3
        lines 1,2,3 are truncated to 35 chars, line 4 is truncated to 35 chars

        Check lines 1,2,3 are truncated to 35 chars, line 4 is truncated to 35 chars

        Check Chris was called

        redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
         */
      }
    }

    "Must submit to Chris and redirect for a GET when Welsh toggle on and country has accented characters switched" in {
      val nonUkAddressForSanitisation              = AddressFromLookup(
        "1 Old Street",
        Some("Paris1"),
        Some("[Paris2]"),
        Some("Paris3"),
        Some("(012345)"),
        Some("Mân-ynysoedd pellennig yr Unol Daleithiau")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, nonUkAddressForSanitisation)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        /* TODO : S5   With the Welsh toggle on, the list of countries changes to Welsh which gives us countries with accented characters.
        Any accented characters would need to be switched. So â becomes a, é becomes e

        AND submit to CHris (DTR-10597), AND redirected to BD-BA-CNF - Change business address confirmation  DTR-10190

        Check country is changed

        Check Chris was called

        redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
         */
      }
    }

    "Must submit to Chris and redirect for a GET when Address line 2 & 3 is missing but line4 has data" in {

      val addressToReformat                        = AddressFromLookup(
        "Line1",
        None,
        None,
        Some("line4"),
        Some("ZZ1 1ZZ"),
        Some("UK")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, addressToReformat)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        /* TODO : M2  If Line 3 is empty and Line 4 is filled, move Line 4 to Line 2
        AND submit to CHris (DTR-10597), AND redirected to BD-BA-CNF - Change business address confirmation  DTR-10190

        Check moved Line 4 to Line 2

        Check Chris was called

        redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
         */
      }
    }

    "Must submit to Chris and redirect for a GET when Address line 2 is missing but line 3 & 4 has data" in {

      val addressToReformat                        = AddressFromLookup(
        "Line1",
        None,
        Some("line3"),
        Some("line4"),
        Some("ZZ1 1ZZ"),
        Some("UK")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, addressToReformat)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        /* TODO : M2  If Line 3 and 4 are filled, move Line 3 to 2 and Line 4 to 3
        AND submit to CHris (DTR-10597), AND redirected to BD-BA-CNF - Change business address confirmation  DTR-10190

        Check moved Line 3 to 2 and Line 4 to 3

        Check Chris was called

        redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
         */
      }
    }

    // TODO : M3 not done

    "Must submit to Chris and redirect for a GET when If Line 2, 3 and 4 are empty, move region or postal code to Line 2" in {

      val addressToReformat                        = AddressFromLookup(
        "Line1",
        None,
        None,
        None,
        Some("ZZ1 1ZZ"),
        Some("UK")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, addressToReformat)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        /* TODO : M4  If Line 2, 3 and 4 are empty, move region or postal code to Line 2
        AND submit to CHris (DTR-10597), AND redirected to BD-BA-CNF - Change business address confirmation  DTR-10190

        Check If Line 2, 3 and 4 are empty, move region or postal code to Line 2

        Check Chris was called

        redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
         */
      }
    }

    "Must submit to Chris and redirect for a GET when If Line 2 is filled and Line 3 and 4 are empty, move region or postal code to Line 3" in {

      val addressToReformat                        = AddressFromLookup(
        "Line1",
        None,
        None,
        None,
        Some("ZZ1 1ZZ"),
        Some("UK")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, addressToReformat)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        /* TODO : M4  If Line 2, 3 and 4 are empty, move region or postal code to Line 2
        AND submit to CHris (DTR-10597), AND redirected to BD-BA-CNF - Change business address confirmation  DTR-10190

        Check If Line 2, 3 and 4 are empty, move region or postal code to Line 2

        Check Chris was called

        redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
         */
      }
    }

    "Must submit to Chris and redirect for a GET when If Line 2 and 3 are filled and 4 is empty, move region or postal code to Line 4" in {

      val addressToReformat                        = AddressFromLookup(
        "Line1",
        None,
        None,
        None,
        Some("ZZ1 1ZZ"),
        Some("UK")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, addressToReformat)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        /* TODO : M4  If Line 2 and 3 are filled and 4 is empty, move region or postal code to Line 4
        AND submit to CHris (DTR-10597), AND redirected to BD-BA-CNF - Change business address confirmation  DTR-10190

        Check If Line 2 and 3 are filled and 4 is empty, move region or postal code to Line 4

        Check Chris was called

        redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
         */
      }
    }

    "Must submit to Chris and redirect for a GET when If Line 2 is empty, Line 3 is filled and Line 4 is empty, move Line 3 to Line 2 and move region or postal code to Line 3" in {

      val addressToReformat                        = AddressFromLookup(
        "Line1",
        None,
        None,
        None,
        Some("ZZ1 1ZZ"),
        Some("UK")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, addressToReformat)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        /* TODO : M4  If Line 2 is empty, Line 3 is filled and Line 4 is empty, move Line 3 to Line 2 and move region or postal code to Line 3
        AND submit to CHris (DTR-10597), AND redirected to BD-BA-CNF - Change business address confirmation  DTR-10190

        Check If Line 2 is empty, Line 3 is filled and Line 4 is empty, move Line 3 to Line 2 and move region or postal code to Line 3

        Check Chris was called

        redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
         */
      }
    }

    "Must submit to Chris and redirect for a GET when If Line 2 and 3 are empty and Line 4 is filled, move Line 4 to Line 2 and move region or postal code to Line 3" in {

      val addressToReformat                        = AddressFromLookup(
        "Line1",
        None,
        None,
        None,
        Some("ZZ1 1ZZ"),
        Some("UK")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, addressToReformat)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        /* TODO : M4  If Line 2 and 3 are empty and Line 4 is filled, move Line 4 to Line 2 and move region or postal code to Line 3
        AND submit to CHris (DTR-10597), AND redirected to BD-BA-CNF - Change business address confirmation  DTR-10190

        Check If Line 2 and 3 are empty and Line 4 is filled, move Line 4 to Line 2 and move region or postal code to Line 3

        Check Chris was called

        redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
         */
      }
    }

    "Must submit to Chris and redirect for a GET when If Line 2 is empty and Line 3 and 4 are filled, move Line 3 to Line 2, move Line 4 to Line 3, and move region or postal code to Line 4" in {

      val addressToReformat                        = AddressFromLookup(
        "Line1",
        None,
        None,
        None,
        Some("ZZ1 1ZZ"),
        Some("UK")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, addressToReformat)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        /* TODO : M4  If Line 2 is empty and Line 3 and 4 are filled, move Line 3 to Line 2, move Line 4 to Line 3, and move region or postal code to Line 4
        AND submit to CHris (DTR-10597), AND redirected to BD-BA-CNF - Change business address confirmation  DTR-10190

        Check If Line 2 is empty and Line 3 and 4 are filled, move Line 3 to Line 2, move Line 4 to Line 3, and move region or postal code to Line 4

        Check Chris was called

        redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
         */
      }
    }

    "Must submit to Chris and redirect for a GET when If Line 2 is filled, Line 3 is empty and Line 4 is filled, move Line 4 to Line 3 and move region or postal code to Line 4" in {

      val addressToReformat                        = AddressFromLookup(
        "Line1",
        None,
        None,
        None,
        Some("ZZ1 1ZZ"),
        Some("UK")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, addressToReformat)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        /* TODO : M4  If Line 2 is filled, Line 3 is empty and Line 4 is filled, move Line 4 to Line 3 and move region or postal code to Line 4
        AND submit to CHris (DTR-10597), AND redirected to BD-BA-CNF - Change business address confirmation  DTR-10190

        Check If Line 2 is filled, Line 3 is empty and Line 4 is filled, move Line 4 to Line 3 and move region or postal code to Line 4

        Check Chris was called

        redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
         */
      }
    }
  }

  "CheckFormattingInterrupterController onPageLoad - trigger ADLK-P screen" - {

    "must return OK and the correct view for a GET when non-UK address Country is Truncated" in {

      val nonUkAddressForTruncatingCountry         = AddressFromLookup(
        "1  Street ",
        Some("LINE2-"),
        Some("LINE3-"),
        Some("LINE4-"),
        Some("ZZ1 1ZZ"),
        Some("South Georgia and South Sandwich Islands")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, nonUkAddressForTruncatingCountry)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        /* TODO : T4
        country is truncated to "South Georgia and South Sand"

        status(result) mustEqual OK

        val doc = Jsoup.parse(contentAsString(result))

        doc.select("h1").text() mustEqual ""

        doc.select("#value").`val`() mustEqual ""

        doc.select(".govuk-button").text() mustEqual "Continue"
         */
      }
    }

    "must return OK and the correct view for a GET when non-UK address has ALL special chars in a line " in {

      val nonUkAddressForReFormatting              =
        AddressFromLookup("1 Old Street", None, Some("@#$%*+=?!~"), Some("London"), Some("012345"), Some("FR"))
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, nonUkAddressForReFormatting)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        /* TODO : S4
        status(result) mustEqual OK

        val doc = Jsoup.parse(contentAsString(result))

        doc.select("h1").text() mustEqual ""

        doc.select("#value").`val`() mustEqual ""

        doc.select(".govuk-button").text() mustEqual "Continue"
         */
      }
    }

    // TODO : M1 not done

    "must return OK and the correct view for a GET when non-UK address cannot be re-formatted" in {

      val nonUkAddressForReFormatting              = AddressFromLookup(
        "1  Street ",
        Some("LINE2-"),
        Some("LINE3-"),
        Some("LINE4-"),
        Some("ZZ1 1ZZ"),
        Some("South Georgia and South Sandwich Islands")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, nonUkAddressForReFormatting)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        /* TODO : M5 Region or postal code is entered in non-UK path and Line 2, 3 or 4 is not empty

        If we have nowhere to populate that line 4 data, then we have to delete it and trigger ADLK-P

        Check Postcode is DELETED and not shown

        status(result) mustEqual OK

        val doc = Jsoup.parse(contentAsString(result))

        doc.select("h1").text() mustEqual ""

        doc.select("#value").`val`() mustEqual ""

        doc.select(".govuk-button").text() mustEqual "Continue"
         */
      }
    }
  }

  "CheckFormattingInterrupterController onPageLoad - errors" - {

    "must redirect to the agent landing page for a GET if no existing data is found" in {

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          controllers.agent.routes.ManageYourDetailsController.onPageLoad().url
      }
    }

    "must redirect an organisation to the access denied page (agent-only page)" in {

      val application = organisationDeniedApplicationBuilder(userAnswers = Some(agentUserAnswersWithNoClients)).build()

      running(application) {
        val result = route(application, FakeRequest(GET, checkFormattingInterrupterRoute)).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.AccessDeniedController.onPageLoad().url
      }
    }
  }

  "CheckFormattingInterrupterController onSubmit" - {
    "must redirect when valid data is submitted" in {

      val ukAddress                                = AddressFromLookup(
        "1  Street ",
        Some("LINE2-"),
        Some("LINE3-"),
        Some("LINE4-"),
        Some("ZZ1 1ZZ"),
        Some("UK")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, ukAddress)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress)).build()

      running(application) {

        val request =
          FakeRequest(POST, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        /* TODO

        Check Chris was called

        redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
         */
        status(result) mustEqual SEE_OTHER
      }
    }

    "must redirect to the agent landing page for a POST if no existing data is found" in {

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request =
          FakeRequest(POST, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          controllers.agent.routes.ManageYourDetailsController.onPageLoad().url
      }
    }
  }
}
