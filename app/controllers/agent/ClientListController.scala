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

package controllers.agent

import controllers.actions.{AuthorisedAction, ClientListCheckAction, DataRequiredAction, DataRetrievalAction}
import forms.agent.ClientSearchFormProvider
import models.{PaginationParams, UserAnswers}
import pages.AgentClientsPage
import play.api.Logging
import play.api.i18n.{I18nSupport, Messages, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import services.ManageService
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import uk.gov.hmrc.play.http.HeaderCarrierConverter
import viewmodels.agent.ClientListViewModel
import views.html.agent.ClientListView

import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class ClientListController @Inject() (
  override val messagesApi: MessagesApi,
  authorise: AuthorisedAction,
  clientListCheck: ClientListCheckAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  manageService: ManageService,
  formProvider: ClientSearchFormProvider,
  val controllerComponents: MessagesControllerComponents,
  view: ClientListView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  private val form = formProvider()

  def onPageLoad(): Action[AnyContent] =
    (authorise andThen clientListCheck andThen getData).async { implicit request =>

      val userAnswers   = request.userAnswers.getOrElse(UserAnswers(request.sessionId))
      val searchQuery   = request.getQueryString("search").getOrElse("")
      val trimmedSearch = searchQuery.trim
      val searchForm    = request.getQueryString("search").fold(form)(_ => form.bindFromRequest())
      val requestedPage = request.getQueryString("page").flatMap(_.toIntOption).getOrElse(1)
      val pageSize      = 10

      val successMessage =
        request.flash.get("clientSuccess") match {
          case Some("clientRemoved") => Some("clientRemoved")
          case _                     => None
        }

      manageService
        .resolveAndStoreAgentClients(userAnswers)
        .map {
          case (Nil, _)     =>
            Redirect(controllers.agent.routes.ManageYourDetailsController.onPageLoad())
          case (clients, _) =>
            ClientListViewModel.filterByField(searchQuery, ClientListViewModel.fromAgentClients(clients)) match {
              case Seq()           =>
                Redirect(controllers.agent.routes.NoResultsFoundController.onPageLoad(trimmedSearch))
              case filteredClients =>
                val totalPages       = (filteredClients.size + pageSize - 1) / pageSize
                val currentPage      = requestedPage.max(1).min(totalPages.max(1))
                val pagination       = PaginationParams(filteredClients.size, pageSize, currentPage)
                val paginatedClients = filteredClients.slice((currentPage - 1) * pageSize, currentPage * pageSize)

                if (searchForm.hasErrors) {
                  BadRequest(view(searchForm, paginatedClients, pagination))
                } else if (searchQuery != trimmedSearch) {
                  Redirect(
                    controllers.agent.routes.ClientListController.onPageLoad().url,
                    request.queryString.updated("search", Seq(trimmedSearch))
                  )
                } else {
                  Ok(view(searchForm, paginatedClients, pagination, successMessage))
                }
            }
        }
        .recover { case e =>
          logger.error("failed to resolve and store agent clients", e)
          Redirect(controllers.routes.SystemErrorController.onPageLoad())
        }
    }

  def downloadClientList(): Action[AnyContent] =
    (authorise andThen clientListCheck andThen getData andThen requireData).async { implicit request =>
      manageService
        .resolveAndStoreAgentClients(request.userAnswers)
        .map {
          case (Nil, _)        =>
            Redirect(controllers.agent.routes.ManageYourDetailsController.onPageLoad())
          case (clientList, _) =>
            val clientsToDownload = ClientListViewModel.fromAgentClients(clientList)

            implicit val msgs: Messages = messagesApi.preferred(request)

            val rows: Seq[String] = clientsToDownload.map { c =>
              val name      = csvEscape(c.clientName)
              val regNumber = csvEscape(c.regNumber)
              val clientRef = csvEscape(c.clientReference)
              s"$name,$regNumber,$clientRef"
            }

            // Prepend a UTF-8 BOM so spreadsheet tools (notably Excel on Windows) detect the
            // encoding and render accented/Welsh characters correctly.
            val bom        = "\uFEFF"
            val csvContent = bom + (csvHeader(msgs) +: rows).mkString("\n")

            Ok(csvContent)
              .as("text/csv; charset=UTF-8")
              .withHeaders(
                "Content-Disposition" -> s"attachment; filename=${msgs("clientList.download.filename")}"
              )
        }
        .recover { case e =>
          logger.error(s"downloadClientList failed: ${e.getMessage}", e)
          Redirect(controllers.routes.SystemErrorController.onPageLoad())
        }
    }

  private def csvHeader(implicit msgs: Messages): String = Seq(
    msgs("clientList.download.th.clientName"),
    msgs("clientList.download.th.regNumber"),
    msgs("clientList.download.th.clientReference")
  ).mkString(",")

  private def csvEscape(raw: String): String = {
    // Guard against CSV formula injection: a cell whose first non-whitespace character is one of
    // these is treated as a formula by spreadsheet tools, so neutralise it with a leading quote.
    val trimmed     = raw.dropWhile(_.isWhitespace)
    val dangerous   = trimmed.nonEmpty && "=+-@".contains(trimmed.head)
    val neutralised = if (dangerous) "'" + raw else raw

    // Wrap every field in double quotes (escaping any internal quotes by doubling)
    // so embedded commas, quotes and newlines don't break the CSV structure.
    "\"" + neutralised.replace("\"", "\"\"") + "\""
  }
}
