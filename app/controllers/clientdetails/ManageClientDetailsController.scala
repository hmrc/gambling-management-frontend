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

package controllers.clientdetails

import pages.clientdetails.ClientReferencePage
import controllers.actions.*
import pages.{AgentClientsPage, SelectedClientPage}
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import viewmodels.agent.client.ClientDetailsSummary
import views.html.clientdetails.ManageClientDetailsView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class ManageClientDetailsController @Inject() (
  override val messagesApi: MessagesApi,
  authorise: AuthorisedAction,
  clientListCheck: ClientListCheckAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  hasClientGuard: HasClientGuard,
  sessionRepository: SessionRepository,
  val controllerComponents: MessagesControllerComponents,
  view: ManageClientDetailsView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad: Action[AnyContent] =
    (authorise
      andThen clientListCheck
      andThen getData
      andThen requireData
      andThen hasClientGuard.currentClient).async { implicit request =>
      request.userAnswers
        .get(SelectedClientPage)
        .flatMap(regNum => AgentClientsPage.findInClientList(request.userAnswers, regNum)) match {
        case Some(client) =>
          val clientReference = client.agentOwnRef.getOrElse("")
          val successMessage  =
            request.flash.get("clientSuccess") match {
              case Some("referenceChanged") => Some("referenceChanged")
              case Some("referenceRemoved") => Some("referenceRemoved")
              case _                        => None
            }
          for {
            updatedAnswers <- Future.fromTry(request.userAnswers.set(ClientReferencePage, clientReference))
            _              <- sessionRepository.set(updatedAnswers)
          } yield Ok(
            view(
              regNumber = client.regNumber,
              summaryList =
                ClientDetailsSummary.rows(client.clientName.getOrElse(""), client.regNumber, clientReference),
              successMessage = successMessage
            )
          )

        case None =>
          logger.warn("no selected client in userAnswers")
          Future.successful(Redirect(controllers.routes.JourneyRecoveryController.onPageLoad()))
      }
    }
}
