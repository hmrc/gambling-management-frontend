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

package services

import base.SpecBase
import config.AppConfig
import connectors.AddressLookupConnector
import models.addresslookup.AddressFromLookup
import models.addresslookup.AddressLookupSectionLabels
import models.addresslookup.{AddressLookupConfigSettings, ConfigBooleanValues, SectionConfig}
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{verify, when}
import org.scalatestplus.mockito.MockitoSugar
import play.api.i18n.{Messages, MessagesApi}
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.{ExecutionContext, Future}

class AddressLookupServiceSpec extends SpecBase with MockitoSugar {

  trait Setup {
    implicit val ec: ExecutionContext = ExecutionContext.global
    implicit val hc: HeaderCarrier    = HeaderCarrier()
    val app                           = applicationBuilder().build()

    val mockConnector = mock[AddressLookupConnector]
    val mockConfig    = testAppConfig
    val service       = new AddressLookupService(mockConnector, testAppConfig)

    val businessAddressConfig = SectionConfig(
      callback =
        mockConfig.host + controllers.addresslookup.routes.AddressLookupController.callback("").url.stripSuffix("?id="),
      labels = AddressLookupSectionLabels.businessAddress,
      booleans = ConfigBooleanValues(ukMode = true, showOrganisation = false, showSearchAgain = true)
    )

    implicit lazy val messages: Messages = app.injector.instanceOf[MessagesApi].preferred(FakeRequest())

  }

  "Business Address" - {
    ".initJourney" - {

      "must initialise an Address Lookup journey with a callback URL and return the on-ramp URL" in new Setup {

        val configCaptor = ArgumentCaptor.forClass(classOf[AddressLookupConfigSettings])
        val onRampUrl    = "/change-business-details/change-address/address-lookup/on-ramp"

        when(mockConnector.initJourney(any[AddressLookupConfigSettings])(any[HeaderCarrier]))
          .thenReturn(Future.successful(onRampUrl))

        val result = service.initJourney(businessAddressConfig).futureValue

        result mustBe onRampUrl

        verify(mockConnector).initJourney(configCaptor.capture())(any[HeaderCarrier])
        val config = configCaptor.getValue

        config.version mustBe 2
        config.options.continueUrl mustBe
          "http://localhost:9000/manage-gambling-tax/address-lookup/callback"
        config.options.homeNavHref mustBe "http://manage-gambling-tax/"
        config.options.serviceHref mustBe "http://manage-gambling-tax/"
        config.options.accessibilityFooterUrl mustBe
          "http://localhost:12346/accessibility-statement/gambling-variations-frontend"
        config.options.deskProServiceName mustBe "gambling-management-frontend"
        config.options.ukMode mustBe true
        config.options.selectPageConfig.showSearchAgainLink mustBe true
        config.options.timeoutConfig mustBe models.addresslookup.TimeoutConfig(
          timeoutAmount = 900,
          timeoutUrl = "http://localhost:9000/manage-gambling-tax/there-is-a-problem",
          timeoutKeepAliveUrl = "http://localhost:9000/manage-gambling-tax/refresh-session"
        )

        config.labels.en.lookupPageLabels.value.title.get mustBe "Find your business address"
        config.labels.en.lookupPageLabels.value.heading.get mustBe "Find your business address"
        config.labels.en.lookupPageLabels.value.postcodeLabel.get mustBe "Postcode"
        config.labels.en.lookupPageLabels.value.filterLabel.get mustBe "Property name or number (optional)"
        config.labels.en.lookupPageLabels.value.submitLabel.get mustBe "Continue"
        config.labels.en.lookupPageLabels.value.manualAddressLinkText.get mustBe "Enter the address manually"
        config.labels.en.confirmPageLabels.value.heading.get mustBe "Review and confirm the business address"
        config.labels.en.confirmPageLabels.value.changeLinkText.get mustBe "Edit address"
        config.labels.en.confirmPageLabels.value.submitLabel.get mustBe "Confirm address"
        config.labels.en.editPageLabels.value.townLabel.get mustBe "County"
        config.labels.en.editPageLabels.value.line3Label.get mustBe "Town or city"
        config.labels.en.editPageLabels.value.heading.get mustBe "Enter your business address"
        config.labels.en.editPageLabels.value.title.get mustBe "Enter your business address"
        config.options.manualAddressEntryConfig.maxLengthErrorMessages.en.addressLine1 mustBe
          "Address line 1 must be 35 characters or less"
        config.options.manualAddressEntryConfig.maxLengthErrorMessages.en.addressLine2 mustBe
          "Address line 2 must be 35 characters or less"
        config.options.manualAddressEntryConfig.maxLengthErrorMessages.en.addressLine3 mustBe
          "Town or city must be 35 characters or less"
        config.options.manualAddressEntryConfig.maxLengthErrorMessages.en.town mustBe
          "County must be 35 characters or less"

        config.options.manualAddressEntryConfig.mandatoryFields mustBe Map(
          "addressLine1" -> true,
          "addressLine2" -> true,
          "addressLine3" -> false,
          "town"         -> false,
          "postcode"     -> false
        )
      }
    }
  }

  ".retrieveAddress" - {

    "must return an address from the connector" in new Setup {

      val address = AddressFromLookup(
        Some("org name"),
        "1 Test Street",
        Some("Testtown"),
        None,
        None,
        Some("AA1 1AA"),
        Some("UK"),
        Some("United Kingdom")
      )

      when(mockConnector.retrieveAddress(any[String])(any[HeaderCarrier], any[ExecutionContext]))
        .thenReturn(Future.successful(address))

      service.retrieveAddress("journey-id").futureValue mustBe address
    }
  }

}
