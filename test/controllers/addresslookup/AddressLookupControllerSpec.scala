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
import config.AppConfig
import models.addresslookup.AddressLookupSectionLabels
import models.addresslookup.{ConfigBooleanValues, SectionConfig}
import models.UserAnswers
import models.addresslookup.AddressFromLookup
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.{verify, when}
import org.scalatestplus.mockito.MockitoSugar
import models.businessdetails.ChrisSubmissionResponse
import pages.addresslookup.AddressFromLookupPage
import pages.businessdetails.BusinessAddressConfirmationPage
import play.api.i18n.Messages
import play.api.inject.bind
import play.api.libs.json.Json
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import services.AddressLookupService
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.Future

class AddressLookupControllerSpec extends SpecBase with MockitoSugar {

  private val addressLookupUrl = "/change-business-details/change-address/address-lookup/on-ramp"

  private val mockAddressLookupService = mock[AddressLookupService]

  "AddressLookup Controller" - {

    "must clear any previous confirmation and redirect to the Address Lookup on-ramp URL when initialising a journey" in {

      val mockSessionRepository = mock[SessionRepository]
      val savedAnswersCaptor    = ArgumentCaptor.forClass(classOf[UserAnswers])
      val previouslyCompleted   = agentUserAnswersWithNoClients
        .set(BusinessAddressConfirmationPage, ChrisSubmissionResponse("ABC123", "2026-10-12T12:00:00"))
        .success
        .value

      when(mockAddressLookupService.initJourney(any[SectionConfig])(any[HeaderCarrier], any[Messages]))
        .thenReturn(Future.successful(addressLookupUrl))
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val application =
        applicationBuilder(userAnswers = Some(previouslyCompleted))
          .overrides(
            bind[AddressLookupService].toInstance(mockAddressLookupService),
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

      running(application) {
        val request = FakeRequest(GET, controllers.addresslookup.routes.AddressLookupController.initialise().url)
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual addressLookupUrl

        verify(mockSessionRepository).set(savedAnswersCaptor.capture())
        savedAnswersCaptor.getValue.get(BusinessAddressConfirmationPage) mustBe None
      }
    }

    "must retrieve and save (and overwrite existing) the confirmed address when Address Lookup returns" in {

      val mockAddressLookupService    = mock[AddressLookupService]
      val mockSessionRepository       = mock[SessionRepository]
      val savedAnswersCaptor          = ArgumentCaptor.forClass(classOf[UserAnswers])
      val address                     = AddressFromLookup(
        Some("org name"),
        "1 Test Street",
        Some("Testtown"),
        None,
        None,
        Some("JE1 1AA"),
        Some("UK"),
        Some("United Kingdom")
      )
      val existingNonUkAddress        =
        AddressFromLookup(
          Some("organisation named"),
          "1 Old Street",
          Some("Paris"),
          None,
          None,
          None,
          Some("FR"),
          Some("France")
        )
      val userAnswersWithNonUkAddress = agentUserAnswersWithNoClients
        .set(AddressFromLookupPage, existingNonUkAddress)
        .success
        .value

      when(mockAddressLookupService.retrieveAddress(any())(any()))
        .thenReturn(Future.successful(address))
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithNonUkAddress))
          .overrides(
            bind[AddressLookupService].toInstance(mockAddressLookupService),
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(GET, controllers.addresslookup.routes.AddressLookupController.callback("journey-id").url)
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.addresslookup.routes.CheckFormattingInterrupterController
          .onPageLoad()
          .url

        verify(mockSessionRepository).set(savedAnswersCaptor.capture())
        savedAnswersCaptor.getValue.get(AddressFromLookupPage).value mustBe address

      }
    }
  }
}
