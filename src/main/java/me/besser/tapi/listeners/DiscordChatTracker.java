package me.besser.tapi.listeners;

import me.besser.tapi.TAPI;
import me.besser.tapi.database.InsertMethods;
import de.erdbeerbaerlp.dcintegration.common.DiscordIntegration;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

public class DiscordChatTracker {


    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        registerDiscordListener();
    }

    private void registerDiscordListener() {
        DiscordIntegration integration = DiscordIntegration.INSTANCE;   // NeoForge will crash if not installed, no check needed

        JDA jda = integration.getJDA();
        var channel = integration.getChannel();
        String channelId = channel != null ? channel.getId() : null;

        if (jda == null || channelId == null || channelId.isBlank()) {
            TAPI.LOGGER.warn("\n");
            TAPI.LOGGER.warn("Discord Integration is missing a bot connection or channel configuration.");
            TAPI.LOGGER.warn("TAPI will not register Discord chat tracking.");
            TAPI.LOGGER.warn("\n");
            return;
        }


        jda.addEventListener(new ListenerAdapter() {

            @Override
            public void onMessageReceived(MessageReceivedEvent event) {
                if (!event.isFromGuild() || !event.getChannel().getId().equals(channelId)) {
                    return;
                }

                Message message = event.getMessage();
                String content = message.getContentRaw();

                if (content.isBlank() || event.getAuthor().isBot()) {
                    return;
                }

                String sender = event.getMember() != null
                        ? event.getMember().getEffectiveName()
                        : event.getAuthor().getName();

                InsertMethods.logChat(
                        null,
                        sender,
                        content,
                        ChatTracker.Type.DISCORD
                );
            }
        });
    }
}
