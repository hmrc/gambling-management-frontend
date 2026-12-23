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

import config.AppConfig
import connectors.AddressLookupConnector
import models.addresslookup.*
import play.api.i18n.Messages
import uk.gov.hmrc.http.HeaderCarrier

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class AddressLookupService @Inject() (
  connector: AddressLookupConnector,
  appConfig: AppConfig
)(implicit ec: ExecutionContext) {

  def initJourney(sectionConfig: SectionConfig)(implicit hc: HeaderCarrier, messages: Messages): Future[String] =
    connector.initJourney(configureAddressLookup(sectionConfig))

  def retrieveAddress(id: String)(implicit hc: HeaderCarrier): Future[AddressFromLookup] =
    connector.retrieveAddress(id)

  def configureAddressLookup(sectionConfig: SectionConfig)(implicit messages: Messages): AddressLookupConfigSettings =
    AddressLookupConfigSettings(
      options = AddressLookupConfigOptions(
        continueUrl = sectionConfig.callback,
        homeNavHref = appConfig.addressLookupHomeNavHref,
        serviceHref = appConfig.addressLookupHomeNavHref,
        signOutHref = appConfig.signOutUrl,
        useNewGovUkServiceNavigation = true,
        accessibilityFooterUrl = appConfig.accessibilityFooterUrl,
        deskProServiceName = appConfig.addressLookupDeskProServiceName,
        timeoutConfig = TimeoutConfig(
          timeoutAmount = appConfig.addressLookupTimeoutAmount,
          timeoutUrl = appConfig.addressLookupTimeoutUrl,
          timeoutKeepAliveUrl = appConfig.addressLookupTimeoutKeepAliveUrl
        ),
        showBackButtons = true,
        includeHMRCBranding = false,
        ukMode = sectionConfig.booleans.ukMode,
        pageHeadingStyle = "govuk-heading-l",
        selectPageConfig = SelectPageConfig(
          proposalListLimit = 100,
          showSearchAgainLink = sectionConfig.booleans.showSearchAgain,
          showNoneOfTheseOption = true
        ),
        confirmPageConfig = ConfirmPageConfig(
          showConfirmChangeText = true
        ),
        manualAddressEntryConfig = ManualAddressEntryConfig(
          line1MaxLength = 35,
          line2MaxLength = 35,
          line3MaxLength = 35,
          townMaxLength = 35,
          mandatoryFields = Map(
            "addressLine1" -> true,
            "addressLine2" -> true,
            "addressLine3" -> false,
            "town"         -> false,
            "postcode"     -> false
          ),
          maxLengthErrorMessages = MaxLengthErrorMessages(
            en = ManualAddressEntryLineContent().messages,
            cy = ManualAddressEntryLineContent().messages
          ),
          showOrganisationName = sectionConfig.booleans.showOrganisation
        )
      ),
      labels = sectionConfig.labels
    )
}
