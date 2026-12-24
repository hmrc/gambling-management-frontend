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
import models.addresslookup.{AddressFromLookup, NormalisedAddress}
import models.businessdetails.{BusinessAddressSubmission, ChrisSubmissionResponse}
import models.{BusinessDetails, NormalMode, UserAnswers}
import org.jsoup.Jsoup
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.{clearInvocations, times, verify, when}
import org.scalamock.clazz.Mock
import org.scalatestplus.mockito.MockitoSugar
import pages.BusinessDetailsPage
import pages.addresslookup.{AddressFromLookupPage, NormalisedAddressPage}
import pages.businessdetails.{BusinessAddressConfirmationPage, ChangeFaxNumberPage}
import play.api.data.Form
import play.api.inject.bind
import play.api.mvc.{Call, Result}
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import services.GamblingService
import uk.gov.hmrc.http.HeaderCarrier
import views.html.businessdetails.ChangeFaxNumberView

import scala.concurrent.Future

class CheckFormattingInterrupterControllerSpec extends SpecBase with MockitoSugar {
  // For Condition's check this doc : https://confluence.tools.tax.service.gov.uk/spaces/RBD/pages/1456275656/Agent+Address+Lookup+incompatibilities%C2%A0
  def onwardRoute = Call("GET", "/foo")

  val formProvider       = new ChangeFaxNumberFormProvider()
  val form: Form[String] = formProvider()

  lazy val checkFormattingInterrupterRoute: String =
    controllers.addresslookup.routes.CheckFormattingInterrupterController.onPageLoad().url

  private val chrisResponse =
    ChrisSubmissionResponse(acknowledgementReference = "ABC123", submissionTimestamp = "2026-10-12T12:00:00")

  private val mockGamblingService = mock[GamblingService]
  when(
    mockGamblingService.updateBusinessAddress(any[BusinessAddressSubmission])(using any[HeaderCarrier])
  ).thenReturn(
    Future.successful(chrisResponse)
  )

  private def checkChrisCalled(expectedAddress: AddressFromLookup) = {
    val captorService = ArgumentCaptor.forClass(classOf[BusinessAddressSubmission])
    verify(mockGamblingService).updateBusinessAddress(captorService.capture())(using any[HeaderCarrier])
    captorService.getValue mustBe BusinessAddressSubmission(
      None,
      expectedAddress.address1,
      expectedAddress.address2.getOrElse("ERROR"),
      expectedAddress.address3,
      expectedAddress.address4,
      expectedAddress.postcode,
      expectedAddress.countryName
    )
  }

  private def checkChrisConfirmationStoredInSession(mockSessionRepository: SessionRepository) = {
    val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
    verify(mockSessionRepository).set(captor.capture())
    val saved  = captor.getValue
    saved.get(BusinessAddressConfirmationPage) mustBe Some(chrisResponse)
    saved.get(AddressFromLookupPage) mustBe None
    saved.get(NormalisedAddressPage) mustBe None
  }

  private def checkAddressIsStoredInSession(
    mockSessionRepository: SessionRepository,
    rawAddress: AddressFromLookup,
    expectedAddress: NormalisedAddress
  ) = {
    val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
    verify(mockSessionRepository).set(captor.capture())
    val saved  = captor.getValue
    saved.get(NormalisedAddressPage) mustBe Some(expectedAddress)
    saved.get(AddressFromLookupPage) mustBe Some(rawAddress)
  }

  private def checkRedirectedToChangeBusinessAddressConfirmation(result: Future[Result]) =
    redirectLocation(
      result
    ).value mustEqual controllers.businessdetails.routes.ChangeBusinessAddressConfirmationController
      .onPageLoad()
      .url

  private def setup(address: AddressFromLookup) = {
    val userAnswersWithNonUkAddress: UserAnswers = agentUserAnswersWithBusinessDetails
      .set(AddressFromLookupPage, address)
      .success
      .value

    clearInvocations(mockGamblingService)
    val mockSessionRepository = mock[SessionRepository]
    when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
    val application           = applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
      .overrides(
        bind[SessionRepository].toInstance(mockSessionRepository),
        bind[GamblingService].toInstance(mockGamblingService)
      )
      .build()
    (application, mockSessionRepository)
  }

  private def checkSubmitChrisAndRedirectToConfirmationScreen(
    address: AddressFromLookup,
    expectedAddress: AddressFromLookup
  ) = {
    val (application, mockSessionRepository) = setup(address)
    running(application) {
      val request = FakeRequest(GET, checkFormattingInterrupterRoute)
      val result  = route(application, request).value
      status(result) mustEqual SEE_OTHER
      checkChrisCalled(expectedAddress)
      checkChrisConfirmationStoredInSession(mockSessionRepository)
      checkRedirectedToChangeBusinessAddressConfirmation(result)
    }
  }
  private def checkFormattingInterrupterViewIsDisplayedAndAddressStoredInSession(
    address: AddressFromLookup,
    expectedAddress: NormalisedAddress
  ) = {
    val (application, mockSessionRepository) = setup(address)
    running(application) {
      val request = FakeRequest(GET, checkFormattingInterrupterRoute)
      val result  = route(application, request).value
      status(result) mustEqual OK
      val doc     = Jsoup.parse(contentAsString(result))
      doc.select("h1").text() mustEqual "Check the formatting of the address"
      doc.select(".govuk-button").text() mustEqual "Submit"
      checkAddressIsStoredInSession(mockSessionRepository, address, expectedAddress)
    }
  }

  "CheckFormattingInterrupterController onPageLoad - silent modifications" - {

    "Condition:R1 - Must submit to Chris and redirect for a GET when UK address has the country removed" in
      List(
        ("UK", "United Kingdom"),
        ("GB", "United Kingdom"),
        ("IM", "Isle of Man"),
        ("GG", "Guernsey"),
        ("JE", "Jersey")
      ).foreach { (countryCode, countryDesc) =>

        val ukAddressForReFormatting = AddressFromLookup(
          None,
          "1 Old Street    ",
          Some("London     "),
          None,
          None,
          Some("ZZ1 1ZZ"),
          Some(countryCode),
          Some(countryDesc)
        )
        val expectedAddress          = AddressFromLookup(
          None,
          "1 Old Street",
          Some("London"),
          None,
          None,
          Some("ZZ1 1ZZ"),
          None,
          None
        )
        checkSubmitChrisAndRedirectToConfirmationScreen(ukAddressForReFormatting, expectedAddress)
      }

    "Condition:R2 - Must submit to Chris and redirect for a GET when UK address has Isle of Man in Town or city" in {

      val ukAddressForReFormatting =
        AddressFromLookup(
          None,
          "1 Old Street",
          Some("Castletown"),
          None,
          Some("Isle of Man"),
          Some("IM9 1ZZ"),
          Some("UK"),
          Some("United Kingdom")
        )
      val expectedAddress          =
        AddressFromLookup(
          None,
          "1 Old Street",
          Some("Castletown"),
          Some("Isle of Man"),
          None,
          Some("IM9 1ZZ"),
          None,
          None
        )
      checkSubmitChrisAndRedirectToConfirmationScreen(ukAddressForReFormatting, expectedAddress)
    }

    "Condition:S2 - Must submit to Chris and redirect for a GET when non-UK address is sanitised of special characters" in {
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
      val expectedAddress             = AddressFromLookup(
        None,
        ",./&'\"-1 Old Street",
        Some(",./&'\"-Paris1"),
        Some(",./&'\"-Paris2"),
        Some(",./&'\"-Paris3"),
        None,
        Some("FR"),
        Some("France")
      )
      checkSubmitChrisAndRedirectToConfirmationScreen(nonUkAddressForSanitisation, expectedAddress)
    }

    "Condition:S3 - Must submit to Chris and redirect for a GET when non-UK address has Special characters in country names removed" in {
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
      val expectedAddress             = AddressFromLookup(
        None,
        "1 Old Street",
        Some("Paris1"),
        Some("Paris2"),
        Some("012345"),
        None,
        Some("CC"),
        Some("Cocos Keeling")
      )
      checkSubmitChrisAndRedirectToConfirmationScreen(nonUkAddressForSanitisation, expectedAddress)
    }

    "Condition:T2 & T3 - Must submit to Chris and redirect for a GET when UK address with special characters is Truncated" in {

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
      val expectedAddress        = AddressFromLookup(
        None,
        ",./&'\"-1 ABCDEFGHIJKLMNOPQR",
        Some(",./&'\"-LINE2-ABCDEFGHIJKLMN"),
        Some(",./&'\"-LINE3-ABCDEFGHIJKLMN"),
        Some("L,./&'\"-INE4-ABCDE"),
        Some("ZZ1 1ZZ"),
        None,
        None
      )
      checkSubmitChrisAndRedirectToConfirmationScreen(ukAddressForTruncating, expectedAddress)
    }

    "Condition:T2 & T3 - Must submit to Chris and redirect for a GET when UK address has Line4 moved up and Truncated to length 27" in {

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
      val expectedAddress        = AddressFromLookup(
        None,
        "ABCDEFGHIJKLMNOPQRSTUVWXYZ-",
        Some("ABCDEFGHIJKLMNOPQRSTUVWXYZ-"),
        None,
        None,
        Some("ZZ1 1ZZ"),
        None,
        None
      )
      checkSubmitChrisAndRedirectToConfirmationScreen(ukAddressForTruncating, expectedAddress)
    }

    "Condition:S5 - Must submit to Chris and redirect for a GET when Welsh toggle on and country has accented characters switched" in {
      val nonUkAddressForSanitisation = AddressFromLookup(
        None,
        "1 Old Street",
        None,
        None,
        Some("Midway Atoll"),
        Some("(012345)"),
        Some("UM"),
        Some("Mân-âêîôûŵŷZ pelle")
      )
      val expectedAddress             = AddressFromLookup(
        None,
        "1 Old Street",
        Some("Midway Atoll"),
        Some("012345"),
        None,
        None,
        Some("UM"),
        Some("ManaeiouwyZ pelle")
      )
      checkSubmitChrisAndRedirectToConfirmationScreen(nonUkAddressForSanitisation, expectedAddress)
    }

    "Condition:M2 - Must submit to Chris and redirect for a GET when Address line 2 & 3 is missing but line4 has data" in {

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
      val expectedAddress   = AddressFromLookup(
        None,
        "Line1",
        Some("line4"),
        None,
        None,
        Some("ZZ1 1ZZ"),
        None,
        None
      )
      checkSubmitChrisAndRedirectToConfirmationScreen(addressToReformat, expectedAddress)
    }

    "Condition:M2 - Must submit to Chris and redirect for a GET when Address line 2 is missing but line 3 & 4 has data" in {

      val addressToReformat = AddressFromLookup(
        None,
        "Line1",
        None,
        Some("line3"),
        Some("line4"),
        Some("ZZ1 1ZZ"),
        Some("UK"),
        Some("United Kingdom")
      )
      val expectedAddress   = AddressFromLookup(
        None,
        "Line1",
        Some("line3"),
        Some("line4"),
        None,
        Some("ZZ1 1ZZ"),
        None,
        None
      )
      checkSubmitChrisAndRedirectToConfirmationScreen(addressToReformat, expectedAddress)
    }

    // Condition: M3 not done/needed

    "Condition:M4 - Must submit to Chris and redirect for a GET when a Non-Uk address with Line 2, 3 and 4 is empty, move region or postal code to Line 2" in {

      val addressToReformat = AddressFromLookup(
        None,
        "Line1",
        None,
        None,
        None,
        Some("ZZ1 1ZZ"),
        Some("FR"),
        Some("France")
      )
      val expectedAddress   = AddressFromLookup(
        None,
        "Line1",
        Some("ZZ1 1ZZ"),
        None,
        None,
        None,
        Some("FR"),
        Some("France")
      )
      checkSubmitChrisAndRedirectToConfirmationScreen(addressToReformat, expectedAddress)
    }

    "Condition:M4 - Must submit to Chris and redirect for a GET when If Line 2 is filled and Line 3 and 4 are empty, move region or postal code to Line 3" in {

      val addressToReformat = AddressFromLookup(
        None,
        "Line1",
        Some("Line2"),
        None,
        None,
        Some("ZZ1 1ZZ"),
        Some("FR"),
        Some("France")
      )
      val expectedAddress   = AddressFromLookup(
        None,
        "Line1",
        Some("Line2"),
        Some("ZZ1 1ZZ"),
        None,
        None,
        Some("FR"),
        Some("France")
      )
      checkSubmitChrisAndRedirectToConfirmationScreen(addressToReformat, expectedAddress)
    }

    "Condition:M4 - Must submit to Chris and redirect for a GET when If Line 2 and 3 are filled and 4 is empty, move region or postal code to Line 4" in {

      val addressToReformat = AddressFromLookup(
        None,
        "Line1",
        Some("Line2"),
        Some("Line3"),
        None,
        Some("ZZ1 1ZZ"),
        Some("FR"),
        Some("France")
      )
      val expectedAddress   = AddressFromLookup(
        None,
        "Line1",
        Some("Line2"),
        Some("Line3"),
        Some("ZZ1 1ZZ"),
        None,
        Some("FR"),
        Some("France")
      )
      checkSubmitChrisAndRedirectToConfirmationScreen(addressToReformat, expectedAddress)
    }

    "Condition:M4 - Must submit to Chris and redirect for a GET when If Line 2 is empty, Line 3 is filled and Line 4 is empty, move Line 3 to Line 2 and move region or postal code to Line 3" in {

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
      checkSubmitChrisAndRedirectToConfirmationScreen(addressToReformat, expectedAddress)
    }

    "Condition:M4 - Must submit to Chris and redirect for a GET when If Line 2 and 3 are empty and Line 4 is filled, move Line 4 to Line 2 and move region or postal code to Line 3" in {

      val addressToReformat = AddressFromLookup(
        None,
        "Line1",
        None,
        None,
        Some("Line4"),
        Some("ZZ1 1ZZ"),
        Some("FR"),
        Some("France")
      )
      val expectedAddress   = AddressFromLookup(
        None,
        "Line1",
        Some("Line4"),
        Some("ZZ1 1ZZ"),
        None,
        None,
        Some("FR"),
        Some("France")
      )
      checkSubmitChrisAndRedirectToConfirmationScreen(addressToReformat, expectedAddress)
    }

    "Condition:M4 - Must submit to Chris and redirect for a GET when If Line 2 is empty and Line 3 and 4 are filled, move Line 3 to Line 2, move Line 4 to Line 3, and move region or postal code to Line 4" in {

      val addressToReformat = AddressFromLookup(
        None,
        "Line1",
        None,
        Some("Line3"),
        Some("Line4"),
        Some("ZZ1 1ZZ"),
        Some("FR"),
        Some("France")
      )
      val expectedAddress   = AddressFromLookup(
        None,
        "Line1",
        Some("Line3"),
        Some("Line4"),
        Some("ZZ1 1ZZ"),
        None,
        Some("FR"),
        Some("France")
      )
      checkSubmitChrisAndRedirectToConfirmationScreen(addressToReformat, expectedAddress)
    }

    "Condition:M4 - Must submit to Chris and redirect for a GET when If Line 2 is filled, Line 3 is empty and Line 4 is filled, move Line 4 to Line 3 and move region or postal code to Line 4" in {
      val addressToReformat = AddressFromLookup(
        None,
        "Line1",
        Some("Line2"),
        None,
        Some("Line4"),
        Some("ZZ1 1ZZ"),
        Some("FR"),
        Some("France")
      )
      val expectedAddress   = AddressFromLookup(
        None,
        "Line1",
        Some("Line2"),
        Some("Line4"),
        Some("ZZ1 1ZZ"),
        None,
        Some("FR"),
        Some("France")
      )
      checkSubmitChrisAndRedirectToConfirmationScreen(addressToReformat, expectedAddress)
    }
  }

  "CheckFormattingInterrupterController onPageLoad - trigger ADLK-P screen" - {

    "Condition:T4 - must return OK and the correct view for a GET when non-UK address Country is Truncated" in {
      val nonUkAddressForTruncatingCountry = AddressFromLookup(
        None,
        "1  Street ",
        Some("LINE2-"),
        Some("LINE3-"),
        Some("LINE4-"),
        None,
        Some("GS"),
        Some("South Georgia and South Sandwich Islands")
      )
      val expectedAddress                  = NormalisedAddress(
        "1  Street",
        "LINE2-",
        Some("LINE3-"),
        Some("LINE4-"),
        None,
        Some("South Georgia and")
      )
      checkFormattingInterrupterViewIsDisplayedAndAddressStoredInSession(
        nonUkAddressForTruncatingCountry,
        expectedAddress
      )
    }

    "Condition:M1 - must return OK and the correct view for a GET when OrganisationName is present and removed" in {
      val ukAddressWithOrganisation = AddressFromLookup(
        Some("HARD YARDS SPORTS LTD"),
        "The Core",
        Some("Bath Lane"),
        Some("Newcastle upon Tyne"),
        None,
        Some("NE4 5TF"),
        Some("GB"),
        Some("United Kingdom")
      )
      val expectedAddress           = NormalisedAddress(
        "The Core",
        "Bath Lane",
        Some("Newcastle upon Tyne"),
        None,
        Some("NE4 5TF"),
        None
      )
      checkFormattingInterrupterViewIsDisplayedAndAddressStoredInSession(
        ukAddressWithOrganisation,
        expectedAddress
      )
    }

    "Condition:M5 - must return OK and the correct view for a GET when non-UK address cannot be re-formatted" in {
      val nonUkAddressForReFormatting = AddressFromLookup(
        None,
        "1  Street",
        Some("LINE2-"),
        Some("LINE3-"),
        Some("LINE4-"),
        Some("ZZ1 1ZZ"),
        Some("FR"),
        Some("France")
      )
      checkFormattingInterrupterViewIsDisplayedAndAddressStoredInSession(
        nonUkAddressForReFormatting,
        NormalisedAddress("1  Street", "LINE2-", Some("LINE3-"), Some("LINE4-"), None, Some("France"))
      )
    }
  }

  "CheckFormattingInterrupterController onPageLoad - trigger ERR-ADLK screen" - {
    "Condition:S4 - must redirect to ERR-ADLK page for a GET when address has ALL special chars so lines 1,2,3,4 are empty" in {
      val nonUkAddressForReFormatting          =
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
      val expectedAddress                      =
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
      val (application, mockSessionRepository) = setup(nonUkAddressForReFormatting)

      running(application) {
        val request = FakeRequest(GET, checkFormattingInterrupterRoute)
        val result  = route(application, request).value
        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual controllers.addresslookup.routes.AddressErrorController
          .onPageLoad()
          .url
      }
    }
  }
  "CheckFormattingInterrupterController - journey already complete (browser back from confirmation)" - {

    val completedAnswers = agentUserAnswersWithBusinessDetails
      .set(BusinessAddressConfirmationPage, chrisResponse)
      .success
      .value
      .set(
        AddressFromLookupPage,
        AddressFromLookup(
          None,
          "1 Old Street",
          Some("London"),
          None,
          None,
          Some("ZZ1 1ZZ"),
          Some("UK"),
          Some("United Kingdom")
        )
      )
      .success
      .value
      .set(NormalisedAddressPage, NormalisedAddress("1 Old Street", "London", None, None, Some("ZZ1 1ZZ"), None))
      .success
      .value

    List(GET, POST).foreach { method =>
      s"must redirect to Check your business details without resubmitting for a $method" in {
        clearInvocations(mockGamblingService)
        val application = applicationBuilder(userAnswers = Some(completedAnswers))
          .overrides(bind[GamblingService].toInstance(mockGamblingService))
          .build()

        running(application) {
          val result = route(application, FakeRequest(method, checkFormattingInterrupterRoute)).value

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual
            controllers.businessdetails.routes.CheckBusinessDetailsController.onPageLoad().url
          verify(mockGamblingService, times(0)).updateBusinessAddress(any())(using any[HeaderCarrier])
        }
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

      val application =
        organisationDeniedApplicationBuilder(userAnswers = Some(agentUserAnswersWithBusinessDetails)).build()

      running(application) {
        val result = route(application, FakeRequest(GET, checkFormattingInterrupterRoute)).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.AccessDeniedController.onPageLoad().url
      }
    }
  }

  "CheckFormattingInterrupterController onSubmit" - {
    "must redirect when valid data is submitted" in {
      val normalisedAddress = NormalisedAddress(
        "1  Street",
        "LINE2-",
        Some("LINE3-"),
        Some("LINE4-"),
        Some("ZZ1 1ZZ"),
        None
      )

      val userAnswers = agentUserAnswersWithBusinessDetails
        .set(NormalisedAddressPage, normalisedAddress)
        .success
        .value

      clearInvocations(mockGamblingService)
      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val application           = applicationBuilder(userAnswers = Some(userAnswers))
        .overrides(
          bind[SessionRepository].toInstance(mockSessionRepository),
          bind[GamblingService].toInstance(mockGamblingService)
        )
        .build()

      running(application) {
        val request = FakeRequest(POST, checkFormattingInterrupterRoute)
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        val captorService = ArgumentCaptor.forClass(classOf[BusinessAddressSubmission])
        verify(mockGamblingService).updateBusinessAddress(captorService.capture())(using any[HeaderCarrier])
        captorService.getValue mustBe BusinessAddressSubmission(
          None,
          "1  Street",
          "LINE2-",
          Some("LINE3-"),
          Some("LINE4-"),
          Some("ZZ1 1ZZ"),
          None
        )
        checkChrisConfirmationStoredInSession(mockSessionRepository)
        checkRedirectedToChangeBusinessAddressConfirmation(result)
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
