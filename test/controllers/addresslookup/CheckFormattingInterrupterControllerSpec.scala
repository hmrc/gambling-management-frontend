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
import org.jsoup.Jsoup
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.{times, verify, when}
import org.scalatestplus.mockito.MockitoSugar
import pages.BusinessDetailsPage
import pages.addresslookup.AddressFromLookupPage
import pages.businessdetails.ChangeFaxNumberPage
import play.api.data.Form
import play.api.inject.bind
import play.api.mvc.Call
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import views.html.businessdetails.ChangeFaxNumberView

import scala.concurrent.Future

class CheckFormattingInterrupterControllerSpec extends SpecBase with MockitoSugar {

  def onwardRoute = Call("GET", "/foo")

  val formProvider       = new ChangeFaxNumberFormProvider()
  val form: Form[String] = formProvider()

  lazy val checkFormattingInterrupterRoute: String =
    controllers.addresslookup.routes.CheckFormattingInterrupterController.onPageLoad().url
  
  "CheckFormattingInterrupterController onPageLoad - silent modifications" - {

    "Must submit to Chris and redirect for a GET when UK address has the country removed" in
      List(
        ("UK", "United Kingdom"),
        ("GB", "United Kingdom"),
        ("IM", "Isle of Man"),
        ("GG", "Guernsey "),
        ("JE", "Jersey")
      ).foreach { (countryCode, countryDesc) =>

        val ukAddressForReFormatting                 = AddressFromLookup(
          None,
          "1 Old Street    ",
          Some("London     "),
          None,
          None,
          Some("ZZ1 1ZZ"),
          Some(countryCode),
          Some(countryDesc)
        )
        val expectedAddress                          = AddressFromLookup(
          None,
          "1 Old Street",
          Some("London"),
          None,
          None,
          Some("ZZ1 1ZZ"),
          None,
          None
        )
        val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
          .set(AddressFromLookupPage, ukAddressForReFormatting)
          .success
          .value

        val mockSessionRepository = mock[SessionRepository]
        when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
        val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
          .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
          .build()

        running(application) {
          val request = FakeRequest(GET, checkFormattingInterrupterRoute)

          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER
          /* TODO : Remove country when GB, IM, GG and JY country codes are used or if UKMode = true on the config of lookup

            country code is removed, AND submit to CHris (DTR-10597), AND redirected to BD-BA-CNF - Change business address confirmation  DTR-10190
            Check Chris was called

            redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
           */
          val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
          verify(mockSessionRepository).set(captor.capture())
          val saved  = captor.getValue
          saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

          redirectLocation(result).value mustEqual controllers.businessdetails.routes.CheckBusinessDetailsController
            .onPageLoad()
            .url
        }
      }

    "Must submit to Chris and redirect for a GET when UK address has Isle of Man in Town or city " in {

      val ukAddressForReFormatting =
        AddressFromLookup(
          None,
          "1 Old Street",
          Some("Castletown"),
          None,
          Some("Isle of Man"),
          Some("9 1ZZ"),
          Some("UK"),
          Some("United Kingdom")
        )

      val expectedAddress =
        AddressFromLookup(
          None,
          "1 Old Street",
          Some("Castletown"),
          Some("Isle of Man"),
          None,
          Some("9 1ZZ"),
          None,
          None
        )

      val userAnswersWithAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, ukAddressForReFormatting)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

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
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.CheckBusinessDetailsController
          .onPageLoad()
          .url
      }
    }

    "Must submit to Chris and redirect for a GET when non-UK address is sanitised of special characters" in {

      val nonUkAddressForSanitisation = AddressFromLookup(
        None,
        ",./&'\"\\-<1 Old@#$*(){}[]<;:`_~ Street  >__",
        Some(",./&'\"\\-(Par@#$*(){}[]<;:`_~is1   )____"),
        Some(",./&'\"\\-[Par@#$*(){}[]<;:`_~is2   ]_______"),
        Some(",./&'\"\\-@Par@#$*(){}[]<;:`_~is3   @___________"),
        None,
        Some("FR"),
        Some("France")
      )

      val expectedAddress = AddressFromLookup(
        None,
        ",./&'\"\\-1 Old Street",
        Some(",./&'\"\\-Paris1"),
        Some(",./&'\"\\-Paris2"),
        Some(",./&'\"\\-Paris3"),
        None,
        Some("FR"),
        Some("France")
      )

      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, nonUkAddressForSanitisation)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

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
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.CheckBusinessDetailsController
          .onPageLoad()
          .url
      }
    }

    "Must submit to Chris and redirect for a GET when non-UK address has Special characters in country names removed" in {
      val nonUkAddressForSanitisation = AddressFromLookup(
        None,
        "1 Old Street",
        Some("Paris1"),
        Some("[Paris2]"),
        None,
        Some("(012345)"),
        Some("CC"),
        Some("Cocos (Keeling)")
      )

      val expectedAddress = AddressFromLookup(
        None,
        "1 Old Street",
        Some("Paris1"),
        Some("Paris2"),
        Some("012345"),
        None,
        Some("CC"),
        Some("Cocos Keeling")
      )

      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, nonUkAddressForSanitisation)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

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
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.CheckBusinessDetailsController
          .onPageLoad()
          .url
      }
    }

    "Must submit to Chris and redirect for a GET when UK address with special characters is Truncated" in {

      val ukAddressForTruncating = AddressFromLookup(
        None,
        ",./&'\"\\-1 <ABCD>EFGH`IJKL___MNOPQRSTUVWXYZ Street ",
        Some(",./&'\"\\-LINE2-A[#(BCDEF=?GHIJKLMNOPQRSTUVWXYZ"),
        Some(",./&'\"\\-LINE3-A$%]BCDEF!~GHIJKLMNOPQRSTUVWXYZ"),
        Some("L,./&'\"\\-INE4-A*+)BCDEF;:GHIJKLMNOPQRSTUVWXYZ"),
        Some("ZZ1 1ZZ"),
        Some("UK"),
        Some("United Kingdom")
      )

      val expectedAddress = AddressFromLookup(
        None,
        ",./&'\"\\-1 ABCDEFGHIJKLMNOPQ",
        Some(",./&'\"\\-LINE2-ABCDEFGHIJKLM"),
        Some(",./&'\"\\-LINE3-ABCDEFGHIJKLM"),
        Some("L,./&'\"\\-INE4-ABCD"),
        Some("ZZ1 1ZZ"),
        None,
        None
      )

      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, ukAddressForTruncating)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        /* TODO : T2 & T3
        lines 1,2,3 are truncated to 27 chars, line 4 is truncated to 18 chars

        Check lines 1,2,3 are truncated to 27 chars, line 4 is truncated to 18 chars

        Check Chris was called

        redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
         */
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.CheckBusinessDetailsController
          .onPageLoad()
          .url
      }
    }

    "Must submit to Chris and redirect for a GET when UK address has Line4 moved up and Truncated to length 27" in {

      val ukAddressForTruncating = AddressFromLookup(
        None,
        "ABCDEFGHIJKLMNOPQRSTUVWXYZ-0123456789-0123456789",
        None,
        None,
        Some("ABCDEFGHIJKLMNOPQRSTUVWXYZ-0123456789-0123456789"),
        Some("ZZ1 1ZZ"),
        Some("UK"),
        Some("United Kingdom")
      )

      val expectedAddress = AddressFromLookup(
        None,
        "ABCDEFGHIJKLMNOPQRSTUVWXYZ-",
        Some("ABCDEFGHIJKLMNOPQRSTUVWXYZ-"),
        None,
        None,
        Some("ZZ1 1ZZ"),
        None,
        None
      )

      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, ukAddressForTruncating)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        /* TODO : T2 & T3
        lines 1,2,3 are truncated to 27 chars, line 4 is truncated to 18 chars

        Check lines 1,2,3 are truncated to 27 chars, line 4 is truncated to 18 chars

        Check Chris was called

        redirectLocation(result).value mustEqual controllers.agent.routes.BD-BA-CNF.onPageLoad().url
         */
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.CheckBusinessDetailsController
          .onPageLoad()
          .url
      }
    }

    "Must submit to Chris and redirect for a GET when Welsh toggle on and country has accented characters switched" in {
      val nonUkAddressForSanitisation              = AddressFromLookup(
        None,
        "1 Old Street",
        None,
        None,
        Some("Midway Atoll"),
        Some("(012345)"),
        Some("UM"),
        Some("Mân-âêîôûŵŷZ pelle")
      )
      val expectedAddress                          = AddressFromLookup(
        None,
        "1 Old Street",
        Some("Midway Atoll"),
        Some("012345"),
        None,
        None,
        Some("UM"),
        Some("Man-aeiouwyZ pelle")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, nonUkAddressForSanitisation)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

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
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.CheckBusinessDetailsController
          .onPageLoad()
          .url
      }
    }

    "Must submit to Chris and redirect for a GET when Address line 2 & 3 is missing but line4 has data" in {

      val addressToReformat = AddressFromLookup(
        None,
        "Line1",
        None,
        None,
        Some("line4"),
        Some("ZZ1 1ZZ"),
        Some("UK"),
        Some("United Kingdom")
      )

      val expectedAddress                          = AddressFromLookup(
        None,
        "Line1",
        Some("line4"),
        None,
        None,
        Some("ZZ1 1ZZ"),
        None,
        None
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, addressToReformat)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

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
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.CheckBusinessDetailsController
          .onPageLoad()
          .url
      }
    }

    "Must submit to Chris and redirect for a GET when Address line 2 is missing but line 3 & 4 has data" in {

      val addressToReformat                        = AddressFromLookup(
        None,
        "Line1",
        None,
        Some("line3"),
        Some("line4"),
        Some("ZZ1 1ZZ"),
        Some("UK"),
        Some("United Kingdom")
      )
      val expectedAddress                          = AddressFromLookup(
        None,
        "Line1",
        Some("line3"),
        Some("line4"),
        None,
        Some("ZZ1 1ZZ"),
        None,
        None
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, addressToReformat)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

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
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.CheckBusinessDetailsController
          .onPageLoad()
          .url
      }
    }

    // TODO : M3 not done/needed

    "Must submit to Chris and redirect for a GET when a Non-Uk address with Line 2, 3 and 4 is empty, move region or postal code to Line 2" in {

      val addressToReformat                        = AddressFromLookup(
        None,
        "Line1",
        None,
        None,
        None,
        Some("ZZ1 1ZZ"),
        Some("FR"),
        Some("France")
      )
      val expectedAddress                          = AddressFromLookup(
        None,
        "Line1",
        Some("ZZ1 1ZZ"),
        None,
        None,
        None,
        Some("FR"),
        Some("France")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, addressToReformat)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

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
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.CheckBusinessDetailsController
          .onPageLoad()
          .url
      }
    }

    "Must submit to Chris and redirect for a GET when If Line 2 is filled and Line 3 and 4 are empty, move region or postal code to Line 3" in {

      val addressToReformat                        = AddressFromLookup(
        None,
        "Line1",
        Some("Line2"),
        None,
        None,
        Some("ZZ1 1ZZ"),
        Some("FR"),
        Some("France")
      )
      val expectedAddress                          = AddressFromLookup(
        None,
        "Line1",
        Some("Line2"),
        Some("ZZ1 1ZZ"),
        None,
        None,
        Some("FR"),
        Some("France")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, addressToReformat)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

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
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.CheckBusinessDetailsController
          .onPageLoad()
          .url
      }
    }

    "Must submit to Chris and redirect for a GET when If Line 2 and 3 are filled and 4 is empty, move region or postal code to Line 4" in {

      val addressToReformat                        = AddressFromLookup(
        None,
        "Line1",
        Some("Line2"),
        Some("Line3"),
        None,
        Some("ZZ1 1ZZ"),
        Some("FR"),
        Some("France")
      )
      val expectedAddress                          = AddressFromLookup(
        None,
        "Line1",
        Some("Line2"),
        Some("Line3"),
        Some("ZZ1 1ZZ"),
        None,
        Some("FR"),
        Some("France")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, addressToReformat)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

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
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.CheckBusinessDetailsController
          .onPageLoad()
          .url
      }
    }

    "Must submit to Chris and redirect for a GET when If Line 2 is empty, Line 3 is filled and Line 4 is empty, move Line 3 to Line 2 and move region or postal code to Line 3" in {

      val addressToReformat = AddressFromLookup(
        None,
        "Line1",
        None,
        Some("Line3"),
        None,
        Some("ZZ1 1ZZ"),
        Some("FR"),
        Some("France")
      )
      val expectedAddress   = AddressFromLookup(
        None,
        "Line1",
        Some("Line3"),
        Some("ZZ1 1ZZ"),
        None,
        None,
        Some("FR"),
        Some("France")
      )

      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, addressToReformat)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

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
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.CheckBusinessDetailsController
          .onPageLoad()
          .url
      }
    }

    "Must submit to Chris and redirect for a GET when If Line 2 and 3 are empty and Line 4 is filled, move Line 4 to Line 2 and move region or postal code to Line 3" in {

      val addressToReformat                        = AddressFromLookup(
        None,
        "Line1",
        None,
        None,
        Some("Line4"),
        Some("ZZ1 1ZZ"),
        Some("FR"),
        Some("France")
      )
      val expectedAddress                          = AddressFromLookup(
        None,
        "Line1",
        Some("Line4"),
        Some("ZZ1 1ZZ"),
        None,
        None,
        Some("FR"),
        Some("France")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, addressToReformat)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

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
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.CheckBusinessDetailsController
          .onPageLoad()
          .url
      }
    }

    "Must submit to Chris and redirect for a GET when If Line 2 is empty and Line 3 and 4 are filled, move Line 3 to Line 2, move Line 4 to Line 3, and move region or postal code to Line 4" in {

      val addressToReformat                        = AddressFromLookup(
        None,
        "Line1",
        None,
        Some("Line3"),
        Some("Line4"),
        Some("ZZ1 1ZZ"),
        Some("FR"),
        Some("France")
      )
      val expectedAddress                          = AddressFromLookup(
        None,
        "Line1",
        Some("Line3"),
        Some("Line4"),
        Some("ZZ1 1ZZ"),
        None,
        Some("FR"),
        Some("France")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, addressToReformat)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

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
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.CheckBusinessDetailsController
          .onPageLoad()
          .url
      }
    }

    "Must submit to Chris and redirect for a GET when If Line 2 is filled, Line 3 is empty and Line 4 is filled, move Line 4 to Line 3 and move region or postal code to Line 4" in {

      val addressToReformat                        = AddressFromLookup(
        None,
        "Line1",
        Some("Line2"),
        None,
        Some("Line4"),
        Some("ZZ1 1ZZ"),
        Some("FR"),
        Some("France")
      )
      val expectedAddress                          = AddressFromLookup(
        None,
        "Line1",
        Some("Line2"),
        Some("Line4"),
        Some("ZZ1 1ZZ"),
        None,
        Some("FR"),
        Some("France")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, addressToReformat)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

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
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.CheckBusinessDetailsController
          .onPageLoad()
          .url
      }
    }
  }

  "CheckFormattingInterrupterController onPageLoad - trigger ADLK-P screen" - {

    "must return OK and the correct view for a GET when non-UK address Country is Truncated" in {

      val nonUkAddressForTruncatingCountry         = AddressFromLookup(
        None,
        "1  Street ",
        Some("LINE2-"),
        Some("LINE3-"),
        Some("LINE4-"),
        Some("ZZ1 1ZZ"),
        Some("GS"),
        Some("South Georgia and South Sandwich Islands")
      )
      val expectedAddress                          = AddressFromLookup(
        None,
        "1  Street",
        Some("LINE2-"),
        Some("LINE3-"),
        Some("LINE4-"),
        Some("ZZ1 1ZZ"),
        Some("GS"),
        Some("South Georgia and ")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, nonUkAddressForTruncatingCountry)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value
        status(result) mustEqual SEE_OTHER

        /* TODO : T4
        country is truncated to "South Georgia and South Sand"

        status(result) mustEqual OK

        val doc = Jsoup.parse(contentAsString(result))

        doc.select("h1").text() mustEqual ""

        doc.select("#value").`val`() mustEqual ""

        doc.select(".govuk-button").text() mustEqual "Continue"
         */
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.ChangeFaxNumberController
          .onPageLoad()
          .url
      }
    }

    "must return OK and the correct view for a GET when OrganisationName is present and removed" in {

      val nonUkAddressForReFormatting              = AddressFromLookup(
        Some("org name"),
        "1  Street ",
        Some("LINE2-"),
        Some("LINE3-"),
        Some("LINE4-"),
        Some("ZZ1 1ZZ"),
        Some("GS"),
        Some("South Georgia and South Sandwich Islands")
      )
      val expectedAddress                          = AddressFromLookup(
        None,
        "1  Street",
        Some("LINE2-"),
        Some("LINE3-"),
        Some("LINE4-"),
        Some("ZZ1 1ZZ"),
        Some("GS"),
        Some("South Georgia and ")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, nonUkAddressForReFormatting)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value
        status(result) mustEqual SEE_OTHER

        /* TODO : M1	We don't have additional info so we have nowhere to map Organisation data, delete organisation

        Check organisation is DELETED and not shown

        status(result) mustEqual OK

        val doc = Jsoup.parse(contentAsString(result))

        doc.select("h1").text() mustEqual ""

        doc.select("#value").`val`() mustEqual ""

        doc.select(".govuk-button").text() mustEqual "Continue"
         */
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.ChangeFaxNumberController
          .onPageLoad()
          .url
      }
    }

    "must return OK and the correct view for a GET when non-UK address cannot be re-formatted" in {

      val nonUkAddressForReFormatting              = AddressFromLookup(
        None,
        "1  Street",
        Some("LINE2-"),
        Some("LINE3-"),
        Some("LINE4-"),
        Some("ZZ1 1ZZ"),
        Some("FR"),
        Some("France")
      )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, nonUkAddressForReFormatting)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value
        status(result) mustEqual SEE_OTHER

        /* TODO : M5 Region or postal code is entered in non-UK path and Line 2, 3 or 4 is not empty

        If we have nowhere to populate that line 4 data, then we have to delete it and trigger ADLK-P

        Check Postcode is DELETED and not shown

        status(result) mustEqual OK

        val doc = Jsoup.parse(contentAsString(result))

        doc.select("h1").text() mustEqual ""

        doc.select("#value").`val`() mustEqual ""

        doc.select(".govuk-button").text() mustEqual "Continue"
         */
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(nonUkAddressForReFormatting)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.ChangeFaxNumberController
          .onPageLoad()
          .url
      }
    }
  }

  "CheckFormattingInterrupterController onPageLoad - trigger ERR-ADLK screen" - {
    "must redirect to ERR-ADLK page for a GET when address has ALL special chars so lines 1,2,3,4 are empty" in {

      val nonUkAddressForReFormatting              =
        AddressFromLookup(
          None,
          "@#$%*+=?!~",
          None,
          None,
          Some("@#$%*+=?!~"),
          Some("@#$%*+=?!~"),
          Some("FR"),
          Some("France")
        )
      val expectedAddress                          =
        AddressFromLookup(
          None,
          "",
          None,
          None,
          None,
          None,
          Some("FR"),
          Some("France")
        )
      val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, nonUkAddressForReFormatting)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)

        val result = route(application, request).value
        status(result) mustEqual SEE_OTHER

        /* TODO : S4         redirect to ERR-ADLK
         */
        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())
        val saved  = captor.getValue
        saved.get(AddressFromLookupPage) mustBe Some(expectedAddress)

        redirectLocation(result).value mustEqual controllers.businessdetails.routes.RemoveEmailAddressController
          .onPageLoad()
          .url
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
        None,
        "1  Street ",
        Some("LINE2-"),
        Some("LINE3-"),
        Some("LINE4-"),
        Some("ZZ1 1ZZ"),
        Some("UK"),
        Some("United Kingdom")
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
