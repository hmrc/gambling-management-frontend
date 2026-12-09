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

package controllers.businessdetails

import com.google.inject.Inject
import controllers.actions.{AgentOnlyAction, BusinessDetailsRequiredAction, DataRequiredAction, DataRetrievalAction}
import forms.businessdetails.RemoveEmailAddressFormProvider
import models.Mode
import navigation.Navigator
import pages.businessdetails.{ChangeEmailAddressPage, RemoveEmailAddressPage}
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.businessdetails.RemoveEmailAddressView

import scala.concurrent.{ExecutionContext, Future}

class RemoveEmailAddressController @Inject() (
  override val messagesApi: MessagesApi,
  sessionRepository: SessionRepository,
  navigator: Navigator,
  agentOnly: AgentOnlyAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  requireBusinessDetails: BusinessDetailsRequiredAction,
  formProvider: RemoveEmailAddressFormProvider,
  val controllerComponents: MessagesControllerComponents,
  view: RemoveEmailAddressView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport {

  private val form = formProvider()

  def onPageLoad(mode: Mode): Action[AnyContent] =
    (agentOnly andThen getData andThen requireData andThen requireBusinessDetails) { implicit request =>
      request.userAnswers.get(ChangeEmailAddressPage) match {
        case Some(emailAddress) =>
          val preparedForm = request.userAnswers.get(RemoveEmailAddressPage).fold(form)(form.fill)
          Ok(view(preparedForm, emailAddress, mode))
        case None               => Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
      }
    }

  def onSubmit(mode: Mode): Action[AnyContent] =
    (agentOnly andThen getData andThen requireData andThen requireBusinessDetails).async { implicit request =>
      request.userAnswers.get(ChangeEmailAddressPage) match {
        case Some(emailAddress) =>
          form
            .bindFromRequest()
            .fold(
              formWithErrors => Future.successful(BadRequest(view(formWithErrors, emailAddress, mode))),
              value =>
                for {
                  updatedAnswers <- Future.fromTry(request.userAnswers.set(RemoveEmailAddressPage, value))
                  _              <- sessionRepository.set(updatedAnswers)
                } yield Redirect(navigator.nextPage(RemoveEmailAddressPage, mode, updatedAnswers))
            )
        case None               => Future.successful(Redirect(controllers.routes.JourneyRecoveryController.onPageLoad()))
      }
    }
}
