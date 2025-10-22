package pro.sky.telegrambot.service;

import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.request.SendMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import pro.sky.telegrambot.model.NotificationTask;
import pro.sky.telegrambot.repository.NotificationTaskRepository;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class TelegramBotService {

    private final Logger logger = LoggerFactory.getLogger(TelegramBotService.class);

    private final NotificationTaskRepository taskRepository;
    private final TelegramBot telegramBot;

    private static final Pattern PATTERN = Pattern.compile("(\\d{2}\\.\\d{2}\\.\\d{4}\\s\\d{2}:\\d{2})(\\s+)(.+)");
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    public TelegramBotService(NotificationTaskRepository taskRepository, TelegramBot telegramBot) {
        this.taskRepository = taskRepository;
        this.telegramBot = telegramBot;
    }

    public void startCommand(Long chatId) {
        String startMessage = "Привет, я - бот напоминалка";
        sendMessage(chatId, startMessage);
    }

    public void creatingReminder(Long chatId, String messageText) {

        NotificationTask task = parseAndCreateTask(chatId, messageText);
            logger.info("Parsing",task.getNotificationDateTime(), task.getMessageText());

            NotificationTask savedTask = taskRepository.save(task);
            logger.info("Saved to DB, ID: {}", savedTask.getId());

            String successMessage = "Напоминание готово";

            sendMessage(chatId, successMessage);

    }

    @Scheduled(cron = "0 * * * * *")
    public void sendScheduledNotifications() {
        LocalDateTime currentTime = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
        List<NotificationTask> tasks = taskRepository.findTasksByDateAndTime(currentTime);

        logger.info("Found tasks");

        for (NotificationTask task : tasks) {
            String reminderMessage = task.getMessageText();
                sendMessage(task.getChatId(), reminderMessage);

                task.markAsSent();
                taskRepository.save(task);

                logger.info("Notification sent");

        }
    }

    private NotificationTask parseAndCreateTask(Long chatId, String message) {
        Matcher matcher = PATTERN.matcher(message);

        if (!matcher.matches()) {
            throw new IllegalArgumentException("Введите в формате: dd.MM.yyyy HH:mm Текст");
        }

        String dateTime = matcher.group(1);
        String text = matcher.group(3);

        LocalDateTime notificationDateTime = LocalDateTime.parse(dateTime, FORMATTER);

        if (notificationDateTime.isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Дата должна быть в будущем");
        }

        return new NotificationTask(chatId, text, notificationDateTime);
    }

    private void sendMessage(Long chatId, String text) {
        SendMessage message = new SendMessage(chatId, text);
        telegramBot.execute(message);
    }
}