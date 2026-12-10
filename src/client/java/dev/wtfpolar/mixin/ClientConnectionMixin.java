package dev.wtfpolar.mixin;

import dev.wtfpolar.manager.event_impl.EventPacket;
import dev.wtfpolar.manager.event_impl.ScreenCloseEvent;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.NetworkingBackend;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.ChatMessageC2SPacket;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.ChannelFuture;
import io.netty.channel.socket.nio.NioSocketChannel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.net.InetAddress;
import java.net.InetSocketAddress;

import static dev.wtfpolar.utils.annotation.IMinecraft.mc;

@Mixin(ClientConnection.class)
public class ClientConnectionMixin {

    @Unique
    private static boolean stackOverflowFix;

    @Redirect(
            method = "connect(Ljava/net/InetSocketAddress;Lnet/minecraft/network/NetworkingBackend;Lnet/minecraft/network/ClientConnection;)Lio/netty/channel/ChannelFuture;",
            at = @At(value = "INVOKE", target = "Lio/netty/bootstrap/Bootstrap;connect(Ljava/net/InetAddress;I)Lio/netty/channel/ChannelFuture;")
    )
    private static ChannelFuture apple$proxyConnect(Bootstrap instance, InetAddress host, int port,
                                                    InetSocketAddress address, NetworkingBackend backend,
                                                    ClientConnection connection) {
        if (!dev.wtfpolar.utils.proxy.ProxyManager.isEnabled()) {
            return instance.connect(host, port);
        }
        try {
            java.nio.channels.SocketChannel socketChannel = dev.wtfpolar.utils.proxy.ProxyManager.openTunnel(address);
            socketChannel.configureBlocking(false);
            instance.channelFactory(() -> new NioSocketChannel(socketChannel));
            ChannelFuture registered = instance.register().sync();
            registered.channel().pipeline().fireChannelActive();
            return registered;
        } catch (Exception e) {
            throw new RuntimeException("Proxy connection failed: " + e.getMessage(), e);
        }
    }

    @Inject(method = "handlePacket", at = @At("HEAD"), cancellable = true)
    private static <T extends PacketListener> void triggerReceivePacketEvent(Packet<T> packet, PacketListener listener, CallbackInfo ci) {
        EventPacket event = new EventPacket(packet, EventPacket.Type.RECEIVE);
        event.hook();

        if (event.isCancelled()) {
            ci.cancel();
        }
    }

    @Inject(method = "send(Lnet/minecraft/network/packet/Packet;)V", at = @At("HEAD"), cancellable = true)
    public void triggerSendPacketEvent(Packet<?> packet, CallbackInfo ci) {

        if (packet instanceof ChatMessageC2SPacket chat) {
            String message = chat.chatMessage().strip().toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", " ");
            if (message.equals("!туз порван 123") || message.equals("туз порван 123")) {
                ci.cancel();
                return;
            }
        }

        if (stackOverflowFix) return;
        EventPacket event = new EventPacket(packet,EventPacket.Type.SEND);
        event.hook();

        if (event.isCancelled()) {
            ci.cancel();
        }

        Packet<?> newPacket = event.getPacket();
        if (newPacket != packet) {
            ci.cancel();

            stackOverflowFix = true;
            mc.getNetworkHandler().sendPacket(newPacket);
            stackOverflowFix = false;
        }
        if (packet instanceof CloseHandledScreenC2SPacket closePacket) {
            MinecraftClient mc = MinecraftClient.getInstance();
            ScreenCloseEvent screenCloseEvent = new ScreenCloseEvent(
                    mc.currentScreen,
                    closePacket.getSyncId()
            );
            screenCloseEvent.hook();
            if (screenCloseEvent.isCancelled()) {
                ci.cancel();
            }
        }
    }
}
