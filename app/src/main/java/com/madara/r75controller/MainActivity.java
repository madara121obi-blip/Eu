package com.madara.r75controller;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.HashMap;

public class MainActivity extends Activity {
    private static final int R75_VENDOR_ID = 0x342D;
    private static final int R75_PRODUCT_ID = 0xE484;
    private static final String ACTION_USB_PERMISSION =
            "com.madara.r75controller.USB_PERMISSION";

    private UsbManager usbManager;
    private TextView statusView;
    private TextView devicesView;
    private BroadcastReceiver permissionReceiver;
    private boolean receiverRegistered = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        usbManager = (UsbManager) getSystemService(Context.USB_SERVICE);
        buildScreen();
        registerPermissionReceiver();
        refreshDevices();
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 24, 24, 24);

        TextView title = new TextView(this);
        title.setText("R75 Controller");
        title.setTextSize(26);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Diagnóstico USB • Firmware original • Sem gravações");
        subtitle.setTextSize(14);
        root.addView(subtitle);

        statusView = new TextView(this);
        statusView.setText("Aguardando leitura USB...");
        statusView.setTextSize(16);
        statusView.setPadding(0, 20, 0, 16);
        root.addView(statusView);

        Button refresh = new Button(this);
        refresh.setText("Atualizar dispositivos USB");
        refresh.setOnClickListener(v -> refreshDevices());
        root.addView(refresh);

        Button authorize = new Button(this);
        authorize.setText("Solicitar autorização do R75");
        authorize.setOnClickListener(v -> requestR75Permission());
        root.addView(authorize);

        Button inspect = new Button(this);
        inspect.setText("Ler descritores HID (somente leitura)");
        inspect.setOnClickListener(v -> inspectHidDescriptors());
        root.addView(inspect);

        Button viaTest = new Button(this);
        viaTest.setText("Testar protocolo VIA (somente leitura)");
        viaTest.setOnClickListener(v -> testViaProtocolReadOnly());
        root.addView(viaTest);

        Button rgbRead = new Button(this);
        rgbRead.setText("Ler configurações RGB (somente leitura)");
        rgbRead.setOnClickListener(v -> readRgbSettings());
        root.addView(rgbRead);

        ScrollView scroll = new ScrollView(this);
        devicesView = new TextView(this);
        devicesView.setTextSize(14);
        devicesView.setTextIsSelectable(true);
        devicesView.setPadding(0, 16, 0, 0);
        scroll.addView(devicesView);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }

    private void registerPermissionReceiver() {
        permissionReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (!ACTION_USB_PERMISSION.equals(intent.getAction())) return;
                UsbDevice device = getUsbDeviceExtra(intent);
                boolean granted = intent.getBooleanExtra(
                        UsbManager.EXTRA_PERMISSION_GRANTED, false);
                if (device != null && granted) {
                    statusView.setText("Autorização concedida pelo Android. Nenhum comando foi enviado.");
                } else {
                    statusView.setText("Autorização USB não concedida.");
                }
                refreshDevices();
            }
        };

        IntentFilter filter = new IntentFilter(ACTION_USB_PERMISSION);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(permissionReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(permissionReceiver, filter);
        }
        receiverRegistered = true;
    }

    private UsbDevice getUsbDeviceExtra(Intent intent) {
        if (Build.VERSION.SDK_INT >= 33) {
            return intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice.class);
        }
        //noinspection deprecation
        return intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
    }

    private void refreshDevices() {
        HashMap<String, UsbDevice> devices = usbManager.getDeviceList();
        StringBuilder out = new StringBuilder();
        out.append("Dispositivos USB encontrados: ").append(devices.size()).append("\n\n");

        boolean r75Found = false;
        for (UsbDevice device : devices.values()) {
            boolean isR75 = device.getVendorId() == R75_VENDOR_ID
                    && device.getProductId() == R75_PRODUCT_ID;
            if (isR75) r75Found = true;

            out.append(isR75 ? "★ ROYAL KLUDGE R75 IDENTIFICADO\n" : "Dispositivo USB\n");
            out.append(String.format("Nome: %s\nVID:PID: %04X:%04X\n",
                    device.getDeviceName(), device.getVendorId(), device.getProductId()));
            out.append("Interfaces: ").append(device.getInterfaceCount()).append("\n");
            out.append("Permissão Android: ")
                    .append(usbManager.hasPermission(device) ? "concedida" : "não concedida")
                    .append("\n");

            for (int i = 0; i < device.getInterfaceCount(); i++) {
                UsbInterface intf = device.getInterface(i);
                out.append("  Interface ").append(i)
                        .append(" • classe ").append(intf.getInterfaceClass())
                        .append(" • subclasse ").append(intf.getInterfaceSubclass())
                        .append(" • protocolo ").append(intf.getInterfaceProtocol())
                        .append("\n");
                for (int e = 0; e < intf.getEndpointCount(); e++) {
                    UsbEndpoint endpoint = intf.getEndpoint(e);
                    out.append("    Endpoint ").append(e)
                            .append(" • endereço 0x")
                            .append(Integer.toHexString(endpoint.getAddress()))
                            .append(" • tipo ").append(endpoint.getType())
                            .append(" • direção ")
                            .append(endpoint.getDirection() == 0 ? "OUT" : "IN")
                            .append(" • pacote ").append(endpoint.getMaxPacketSize())
                            .append("\n");
                }
            }
            out.append("\n");
        }

        if (devices.isEmpty()) {
            out.append("Conecte o R75 ao celular usando USB OTG e toque em Atualizar.");
        } else if (!r75Found) {
            out.append("O R75 (342D:E484) não apareceu. Confira o cabo/adaptador OTG.");
        }
        devicesView.setText(out.toString());
        if (r75Found) {
            statusView.setText("R75 encontrado. Próximo passo: autorização USB do Android.");
        } else {
            statusView.setText("Aguardando o Royal Kludge R75 (342D:E484).");
        }
    }


    // Reads HID report descriptors only. It does not send feature/output reports
    // and does not modify keyboard settings or firmware.
    private void inspectHidDescriptors() {
        UsbDevice target = null;
        for (UsbDevice device : usbManager.getDeviceList().values()) {
            if (device.getVendorId() == R75_VENDOR_ID
                    && device.getProductId() == R75_PRODUCT_ID) {
                target = device;
                break;
            }
        }

        if (target == null) {
            statusView.setText("R75 não encontrado. Conecte o teclado e atualize a lista.");
            return;
        }
        if (!usbManager.hasPermission(target)) {
            statusView.setText("Autorize o acesso USB ao R75 antes de ler os descritores.");
            return;
        }

        UsbDeviceConnection connection = usbManager.openDevice(target);
        if (connection == null) {
            statusView.setText("Não foi possível abrir a conexão USB com o R75.");
            return;
        }

        StringBuilder report = new StringBuilder();
        report.append("LEITURA DOS DESCRITORES HID — SOMENTE LEITURA\\n");
        report.append("Nenhum comando RGB ou gravação foi enviado.\\n\\n");

        try {
            for (int interfaceId = 0; interfaceId < target.getInterfaceCount(); interfaceId++) {
                UsbInterface intf = target.getInterface(interfaceId);
                if (intf.getInterfaceClass() != 3) continue;

                boolean claimed = connection.claimInterface(intf, true);
                report.append("Interface ").append(interfaceId)
                        .append(" — claim ").append(claimed ? "OK" : "falhou").append("\\n");
                if (!claimed) continue;

                byte[] buffer = new byte[512];
                // Standard GET_DESCRIPTOR(HID report descriptor), interface recipient.
                int length = connection.controlTransfer(
                        0x81, 0x06, 0x2200, interfaceId, buffer, buffer.length, 1500);

                report.append("Bytes lidos: ").append(length).append("\\n");
                if (length > 0) {
                    for (int i = 0; i < length; i++) {
                        report.append(String.format("%02X ", buffer[i] & 0xFF));
                        if ((i + 1) % 16 == 0) report.append("\\n");
                    }
                    report.append("\\n");
                } else {
                    report.append("O Android/teclado não retornou o descritor nesta interface.\\n");
                }
                connection.releaseInterface(intf);
                report.append("\\n");
            }
        } catch (Exception e) {
            report.append("Erro na leitura: ").append(e.getClass().getSimpleName())
                    .append(": ").append(e.getMessage()).append("\\n");
        } finally {
            connection.close();
        }

        devicesView.setText(report.toString());
        statusView.setText("Leitura HID concluída. Envie o resultado para análise.");
    }


    // Sends only the VIA protocol-version query (command 0x01) on the
    // vendor-defined HID interface. This does not change RGB, keymaps or firmware.
    private void testViaProtocolReadOnly() {
        UsbDevice target = null;
        for (UsbDevice device : usbManager.getDeviceList().values()) {
            if (device.getVendorId() == R75_VENDOR_ID
                    && device.getProductId() == R75_PRODUCT_ID) {
                target = device;
                break;
            }
        }
        if (target == null || !usbManager.hasPermission(target)) {
            statusView.setText(target == null
                    ? "R75 não encontrado. Conecte e atualize os dispositivos."
                    : "Autorize o acesso USB ao R75 primeiro.");
            return;
        }

        UsbInterface viaInterface = null;
        for (int i = 0; i < target.getInterfaceCount(); i++) {
            UsbInterface candidate = target.getInterface(i);
            if (candidate.getInterfaceClass() == 3
                    && candidate.getInterfaceSubclass() == 0
                    && candidate.getInterfaceProtocol() == 0
                    && candidate.getEndpointCount() >= 2) {
                viaInterface = candidate;
                break;
            }
        }
        if (viaInterface == null) {
            statusView.setText("Interface HID de protocolo não encontrada.");
            return;
        }

        UsbEndpoint in = null;
        UsbEndpoint out = null;
        for (int i = 0; i < viaInterface.getEndpointCount(); i++) {
            UsbEndpoint ep = viaInterface.getEndpoint(i);
            if (ep.getType() == UsbConstants.USB_ENDPOINT_XFER_INT) {
                if (ep.getDirection() == UsbConstants.USB_DIR_IN) in = ep;
                if (ep.getDirection() == UsbConstants.USB_DIR_OUT) out = ep;
            }
        }
        if (in == null || out == null || in.getMaxPacketSize() < 32
                || out.getMaxPacketSize() < 32) {
            statusView.setText("Endpoints interrupt IN/OUT de 32 bytes não encontrados.");
            return;
        }

        UsbDeviceConnection connection = usbManager.openDevice(target);
        if (connection == null) {
            statusView.setText("Não foi possível abrir o R75.");
            return;
        }

        StringBuilder result = new StringBuilder();
        result.append("TESTE VIA — CONSULTA SOMENTE LEITURA\n");
        result.append("Comando: 0x01 (versão do protocolo)\n");
        result.append("Nenhum ajuste RGB, tecla ou firmware foi alterado.\n\n");
        try {
            if (!connection.claimInterface(viaInterface, true)) {
                result.append("Falha ao reservar a interface HID.");
            } else {
                byte[] request = new byte[32];
                request[0] = 0x01;
                int sent = connection.bulkTransfer(out, request, request.length, 1000);
                result.append("Bytes enviados: ").append(sent).append("/32\n");
                if (sent >= 0) {
                    byte[] response = new byte[32];
                    int received = connection.bulkTransfer(in, response, response.length, 1500);
                    result.append("Bytes recebidos: ").append(received).append("\n");
                    if (received > 0) {
                        result.append("Resposta: ");
                        for (int i = 0; i < received; i++) {
                            result.append(String.format("%02X ", response[i] & 0xFF));
                        }
                        result.append("\n");
                        result.append((response[0] & 0xFF) == 0x01
                                ? "\nResposta ecoa o comando 0x01: protocolo respondeu.\n"
                                : "\nResposta recebida; precisamos interpretar o formato.\n");
                    } else {
                        result.append("Sem resposta dentro do tempo limite.\n");
                    }
                } else {
                    result.append("Falha ao enviar a consulta.\n");
                }
                connection.releaseInterface(viaInterface);
            }
        } catch (Exception e) {
            result.append("Erro: ").append(e.getClass().getSimpleName())
                    .append(": ").append(e.getMessage()).append("\n");
        } finally {
            connection.close();
        }
        devicesView.setText(result.toString());
        statusView.setText("Consulta VIA concluída. Envie o resultado.");
    }


    // Reads VIA custom lighting values only. No SET or SAVE command is sent.
    private void readRgbSettings() {
        UsbDevice target = null;
        for (UsbDevice device : usbManager.getDeviceList().values()) {
            if (device.getVendorId() == R75_VENDOR_ID
                    && device.getProductId() == R75_PRODUCT_ID) {
                target = device;
                break;
            }
        }
        if (target == null || !usbManager.hasPermission(target)) {
            statusView.setText(target == null
                    ? "R75 não encontrado. Conecte e atualize os dispositivos."
                    : "Autorize o acesso USB ao R75 primeiro.");
            return;
        }

        UsbInterface viaInterface = null;
        for (int i = 0; i < target.getInterfaceCount(); i++) {
            UsbInterface candidate = target.getInterface(i);
            if (candidate.getInterfaceClass() == 3
                    && candidate.getInterfaceSubclass() == 0
                    && candidate.getInterfaceProtocol() == 0
                    && candidate.getEndpointCount() >= 2) {
                viaInterface = candidate;
                break;
            }
        }
        if (viaInterface == null) {
            statusView.setText("Interface HID de protocolo não encontrada.");
            return;
        }

        UsbEndpoint in = null;
        UsbEndpoint out = null;
        for (int i = 0; i < viaInterface.getEndpointCount(); i++) {
            UsbEndpoint ep = viaInterface.getEndpoint(i);
            if (ep.getType() == UsbConstants.USB_ENDPOINT_XFER_INT) {
                if (ep.getDirection() == UsbConstants.USB_DIR_IN) in = ep;
                if (ep.getDirection() == UsbConstants.USB_DIR_OUT) out = ep;
            }
        }
        if (in == null || out == null || in.getMaxPacketSize() < 32
                || out.getMaxPacketSize() < 32) {
            statusView.setText("Endpoints HID interrupt de 32 bytes não encontrados.");
            return;
        }

        UsbDeviceConnection connection = usbManager.openDevice(target);
        if (connection == null) {
            statusView.setText("Não foi possível abrir o R75.");
            return;
        }

        StringBuilder result = new StringBuilder();
        result.append("LEITURA RGB — SOMENTE LEITURA\n");
        result.append("Consultas VIA CUSTOM_GET (0x08), canal 3.\n");
        result.append("Nenhum ajuste ou gravação será enviado.\n\n");
        String[] names = {"Brilho", "Efeito", "Velocidade", "Cor"};
        try {
            if (!connection.claimInterface(viaInterface, true)) {
                result.append("Falha ao reservar a interface HID.");
            } else {
                for (int id = 1; id <= 4; id++) {
                    byte[] request = new byte[32];
                    request[0] = 0x08;
                    request[1] = 0x03;
                    request[2] = (byte) id;
                    int sent = connection.bulkTransfer(out, request, request.length, 1000);
                    result.append(names[id - 1]).append(" — enviados: ")
                            .append(sent).append("/32");
                    if (sent >= 0) {
                        byte[] response = new byte[32];
                        int received = connection.bulkTransfer(in, response,
                                response.length, 1500);
                        result.append(" • recebidos: ").append(received).append("\n");
                        if (received > 0) {
                            result.append("  Resposta: ");
                            for (int i = 0; i < received; i++) {
                                result.append(String.format("%02X ", response[i] & 0xFF));
                            }
                            result.append("\n");
                        } else {
                            result.append("  Sem resposta para esta consulta.\n");
                        }
                    } else {
                        result.append("\n  Falha ao enviar consulta.\n");
                    }
                }
                connection.releaseInterface(viaInterface);
            }
        } catch (Exception e) {
            result.append("Erro: ").append(e.getClass().getSimpleName())
                    .append(": ").append(e.getMessage()).append("\n");
        } finally {
            connection.close();
        }
        devicesView.setText(result.toString());
        statusView.setText("Leitura RGB concluída. Envie o resultado para análise.");
    }

    private void requestR75Permission() {
        for (UsbDevice device : usbManager.getDeviceList().values()) {
            if (device.getVendorId() == R75_VENDOR_ID
                    && device.getProductId() == R75_PRODUCT_ID) {
                if (usbManager.hasPermission(device)) {
                    statusView.setText("O Android já autorizou este app a acessar o R75.");
                    return;
                }
                Intent intent = new Intent(ACTION_USB_PERMISSION);
                intent.setPackage(getPackageName());
                int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
                PendingIntent permissionIntent = PendingIntent.getBroadcast(
                        this, 0, intent, flags);
                usbManager.requestPermission(device, permissionIntent);
                statusView.setText("Pedido de autorização enviado. Responda à janela do Android.");
                return;
            }
        }
        statusView.setText("R75 não encontrado. Conecte o teclado e atualize a lista.");
    }

    @Override
    protected void onDestroy() {
        if (receiverRegistered) {
            unregisterReceiver(permissionReceiver);
            receiverRegistered = false;
        }
        super.onDestroy();
    }
}
