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

import config.AppConfig
import controllers.actions.*
import models.addresslookup.{AddressFromLookup, AddressLookupSectionLabels, ConfigBooleanValues, SectionConfig}
import pages.addresslookup.AddressFromLookupPage
import pages.businessdetails.BusinessAddressConfirmationPage
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import services.AddressLookupService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class AddressLookupController @Inject() (
  override val messagesApi: MessagesApi,
  addressLookupService: AddressLookupService,
  sessionRepository: SessionRepository,
  agentOnly: AgentOnlyAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  appConfig: AppConfig,
  val controllerComponents: MessagesControllerComponents
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport {

  def initialise(): Action[AnyContent] =
    (agentOnly andThen getData andThen requireData).async { implicit request =>
      for {
        removedConfirmation <- Future.fromTry(request.userAnswers.remove(BusinessAddressConfirmationPage))
        _                   <- sessionRepository.set(removedConfirmation)
        url                 <- addressLookupService.initJourney(
                                 SectionConfig(
                                   callback = appConfig.host + controllers.addresslookup.routes.AddressLookupController
                                     .callback("")
                                     .url
                                     .stripSuffix("?id="),
                                   labels = AddressLookupSectionLabels.businessAddress,
                                   booleans = ConfigBooleanValues(ukMode = false, showOrganisation = false, showSearchAgain = true)
                                 )
                               )
      } yield Redirect(url)
    }

  def callback(id: String): Action[AnyContent] =
    (agentOnly andThen getData andThen requireData).async { implicit request =>
      for {
        address                <- addressLookupService.retrieveAddress(id)
        userAnswersWithAddress <- Future.fromTry(request.userAnswers.set(AddressFromLookupPage, address))
        _                      <- sessionRepository.set(userAnswersWithAddress)
      } yield Redirect(controllers.addresslookup.routes.CheckFormattingInterrupterController.onPageLoad())
    }

}
