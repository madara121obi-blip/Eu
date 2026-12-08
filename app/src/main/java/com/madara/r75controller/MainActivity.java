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
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import java.util.HashMap;

public class MainActivity extends Activity {
    private static final int R75_VENDOR_ID = 0x342D;
    private static final int R75_PRODUCT_ID = 0xE484;
    private static final String ACTION_USB_PERMISSION =
            "com.madara.r75controller.USB_PERMISSION";

    private UsbManager usbManager;
    private TextView statusView;
    private TextView devicesView;\n    private KeyRgbEditorView keyRgbEditor;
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

        ScrollView scroll = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        TextView rgbTitle = new TextView(this);
        rgbTitle.setText("CONTROLES RGB");
        rgbTitle.setTextSize(20);
        rgbTitle.setPadding(0, 18, 0, 8);
        content.addView(rgbTitle);

        TextView rgbInfo = new TextView(this);
        rgbInfo.setText("Ajustes VIA para o R75 • as alterações são enviadas ao teclado ao tocar em Aplicar.");
        content.addView(rgbInfo);

        SeekBar brightness = addSeekBar(content, "Brilho", 255, 160);
        Button applyBrightness = new Button(this);
        applyBrightness.setText("Aplicar brilho");
        applyBrightness.setOnClickListener(v -> sendRgbValue(1, brightness.getProgress()));
        content.addView(applyBrightness);

        TextView effectLabel = new TextView(this);
        effectLabel.setText("Efeito RGB (0–43)");
        content.addView(effectLabel);
        Spinner effectSpinner = new Spinner(this);
        String[] effects = new String[44];
        for (int i = 0; i < effects.length; i++) effects[i] = "Efeito " + i;
        ArrayAdapter<String> effectAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, effects);
        effectAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        effectSpinner.setAdapter(effectAdapter);
        content.addView(effectSpinner);
        Button applyEffect = new Button(this);
        applyEffect.setText("Aplicar efeito");
        applyEffect.setOnClickListener(v -> sendRgbValue(2, effectSpinner.getSelectedItemPosition()));
        content.addView(applyEffect);

        SeekBar speed = addSeekBar(content, "Velocidade", 255, 128);
        Button applySpeed = new Button(this);
        applySpeed.setText("Aplicar velocidade");
        applySpeed.setOnClickListener(v -> sendRgbValue(3, speed.getProgress()));
        content.addView(applySpeed);

        SeekBar hue = addSeekBar(content, "Matiz / Hue", 255, 0);
        SeekBar saturation = addSeekBar(content, "Saturação", 255, 255);
        Button applyColor = new Button(this);
        applyColor.setText("Aplicar cor");
        applyColor.setOnClickListener(v -> sendRgbColor(hue.getProgress(), saturation.getProgress()));
        content.addView(applyColor);

        Button saveRgb = new Button(this);
        saveRgb.setText("Salvar RGB na memória do teclado");
        saveRgb.setOnClickListener(v -> saveRgbSettings());
        content.addView(saveRgb);

        Button rgbRead = new Button(this);
        rgbRead.setText("Ler configurações RGB");
        rgbRead.setOnClickListener(v -> readRgbSettings());
        content.addView(rgbRead);

        TextView perKeyTitle = new TextView(this);
        perKeyTitle.setText("EDITOR RGB POR TECLA");
        perKeyTitle.setTextSize(20);
        perKeyTitle.setPadding(0, 22, 0, 8);
        content.addView(perKeyTitle);

        TextView perKeyInfo = new TextView(this);
        perKeyInfo.setText("Pinte cada tecla tocando nela. Escolha a cor na roleta ou use as paletas. O desenho fica salvo neste celular; envio individual ao teclado depende de confirmar o protocolo do firmware.");
        content.addView(perKeyInfo);

        keyRgbEditor = new KeyRgbEditorView(this);
        int savedKeyColors = getPreferences(MODE_PRIVATE).getInt("key_rgb_profile_count", 0);
        if (savedKeyColors == 75) {
            int[] restored = new int[75];
            for (int i = 0; i < restored.length; i++) {
                restored[i] = getPreferences(MODE_PRIVATE).getInt("key_rgb_" + i, 0xFF202630);
            }
            keyRgbEditor.setKeyColors(restored);
        }
        content.addView(keyRgbEditor, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(700)));

        SeekBar editorBrightness = addSeekBar(content, "Brilho da prévia", 100, 100);
        editorBrightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                keyRgbEditor.setBrightness(value / 100f);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });

        Button saveKeyDesign = new Button(this);
        saveKeyDesign.setText("Salvar meu desenho de teclas");
        saveKeyDesign.setOnClickListener(v -> saveKeyRgbProfile());
        content.addView(saveKeyDesign);

        Button hardwareKeyDesign = new Button(this);
        hardwareKeyDesign.setText("Enviar desenho ao teclado — aguardando validação");
        hardwareKeyDesign.setEnabled(false);
        content.addView(hardwareKeyDesign);

        TextView keysTitle = new TextView(this);
        keysTitle.setText("TECLAS, CAMADAS E MACROS");
        keysTitle.setTextSize(20);
        keysTitle.setPadding(0, 22, 0, 8);
        content.addView(keysTitle);

        TextView keysInfo = new TextView(this);
        keysInfo.setText("Descoberta VIA sem alterar o mapa de teclas. A edição será liberada depois de identificar a matriz correta do seu R75.");
        content.addView(keysInfo);

        Button discoverKeymap = new Button(this);
        discoverKeymap.setText("Descobrir camadas e macros");
        discoverKeymap.setOnClickListener(v -> discoverKeymapFeatures());
        content.addView(discoverKeymap);

        Button readLayerCount = new Button(this);
        readLayerCount.setText("Consultar quantidade de camadas");
        readLayerCount.setOnClickListener(v -> queryViaCommand(0x11, "Quantidade de camadas"));
        content.addView(readLayerCount);

        Button readMacroCount = new Button(this);
        readMacroCount.setText("Consultar quantidade de macros");
        readMacroCount.setOnClickListener(v -> queryViaCommand(0x0C, "Quantidade de macros"));
        content.addView(readMacroCount);

        Button readMacroSize = new Button(this);
        readMacroSize.setText("Consultar espaço de macros");
        readMacroSize.setOnClickListener(v -> queryViaCommand(0x0D, "Tamanho do buffer de macros"));
        content.addView(readMacroSize);

        Button keymapNotice = new Button(this);
        keymapNotice.setText("Remapeamento de teclas — verificar matriz");
        keymapNotice.setOnClickListener(v -> devicesView.setText(
                "O protocolo VIA respondeu. Para liberar o remapeamento com segurança, precisamos identificar as dimensões e a disposição física da matriz deste firmware.\n\nNenhum código de tecla foi gravado."));
        content.addView(keymapNotice);

        Button macroNotice = new Button(this);
        macroNotice.setText("Editor de macros — verificar suporte");
        macroNotice.setOnClickListener(v -> devicesView.setText(
                "O suporte a macros será confirmado consultando a contagem e o tamanho do buffer. Este botão não grava nem apaga macros." ));
        content.addView(macroNotice);

        TextView diagnosticsTitle = new TextView(this);
        diagnosticsTitle.setText("DIAGNÓSTICO / RESULTADOS");
        diagnosticsTitle.setTextSize(18);
        diagnosticsTitle.setPadding(0, 20, 0, 8);
        content.addView(diagnosticsTitle);

        devicesView = new TextView(this);
        devicesView.setTextSize(14);
        devicesView.setTextIsSelectable(true);
        devicesView.setPadding(0, 8, 0, 0);
        content.addView(devicesView);
        scroll.addView(content);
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



    // Safe VIA metadata discovery: all commands below are queries only.
    private void discoverKeymapFeatures() {
        StringBuilder report = new StringBuilder();
        report.append("DESCOBERTA VIA — SOMENTE LEITURA\n");
        report.append("Consultas de camadas e macros; nenhuma tecla será remapeada.\n\n");
        report.append(queryViaCommandText(0x11, "Quantidade de camadas"));
        report.append(queryViaCommandText(0x0C, "Quantidade de macros"));
        report.append(queryViaCommandText(0x0D, "Tamanho do buffer de macros"));
        devicesView.setText(report.toString());
        statusView.setText("Descoberta concluída. Envie o resultado para liberar os editores.");
    }

    private void queryViaCommand(int command, String label) {
        devicesView.setText(queryViaCommandText(command, label));
        statusView.setText("Consulta concluída. Nenhuma configuração foi alterada.");
    }

    private String queryViaCommandText(int command, String label) {
        UsbDevice target = null;
        for (UsbDevice device : usbManager.getDeviceList().values()) {
            if (device.getVendorId() == R75_VENDOR_ID
                    && device.getProductId() == R75_PRODUCT_ID) {
                target = device;
                break;
            }
        }
        if (target == null) return label + ": R75 não encontrado.\n";
        if (!usbManager.hasPermission(target)) return label + ": autorização USB necessária.\n";

        UsbInterface intf = null;
        for (int i = 0; i < target.getInterfaceCount(); i++) {
            UsbInterface candidate = target.getInterface(i);
            if (candidate.getInterfaceClass() == 3 && candidate.getEndpointCount() >= 2
                    && candidate.getInterfaceSubclass() == 0
                    && candidate.getInterfaceProtocol() == 0) {
                intf = candidate;
                break;
            }
        }
        if (intf == null) return label + ": interface VIA não encontrada.\n";

        UsbEndpoint in = null, out = null;
        for (int i = 0; i < intf.getEndpointCount(); i++) {
            UsbEndpoint ep = intf.getEndpoint(i);
            if (ep.getType() == UsbConstants.USB_ENDPOINT_XFER_INT) {
                if (ep.getDirection() == UsbConstants.USB_DIR_IN) in = ep;
                if (ep.getDirection() == UsbConstants.USB_DIR_OUT) out = ep;
            }
        }
        if (in == null || out == null) return label + ": endpoints não encontrados.\n";

        UsbDeviceConnection connection = usbManager.openDevice(target);
        if (connection == null) return label + ": falha ao abrir USB.\n";
        StringBuilder line = new StringBuilder(label).append(" (0x")
                .append(String.format("%02X", command)).append("): ");
        boolean claimed = false;
        try {
            claimed = connection.claimInterface(intf, true);
            if (!claimed) return line.append("falha ao reservar interface.\n").toString();
            byte[] request = new byte[32];
            request[0] = (byte) command;
            int sent = connection.bulkTransfer(out, request, request.length, 1000);
            if (sent != 32) return line.append("envio falhou (").append(sent).append(").\n").toString();
            byte[] response = new byte[32];
            int received = connection.bulkTransfer(in, response, response.length, 1500);
            if (received <= 0) return line.append("sem resposta (").append(received).append(").\n").toString();
            line.append(received).append(" bytes • ");
            for (int i = 0; i < received; i++) {
                line.append(String.format("%02X ", response[i] & 0xFF));
            }
            line.append("\n");
        } catch (Exception e) {
            line.append("erro ").append(e.getClass().getSimpleName())
                    .append(": ").append(e.getMessage()).append("\n");
        } finally {
            if (claimed) connection.releaseInterface(intf);
            connection.close();
        }
        return line.toString();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void saveKeyRgbProfile() {
        if (keyRgbEditor == null) return;
        int[] colors = keyRgbEditor.getKeyColors();
        android.content.SharedPreferences.Editor prefs = getPreferences(MODE_PRIVATE).edit();
        for (int i = 0; i < colors.length; i++) prefs.putInt("key_rgb_" + i, colors[i]);
        prefs.putInt("key_rgb_profile_count", colors.length);
        prefs.apply();
        statusView.setText("Desenho RGB salvo no celular. Ainda não foi enviado ao teclado.");
    }

    private SeekBar addSeekBar(LinearLayout parent, String label, int max, int initial) {
        TextView text = new TextView(this);
        text.setText(label + ": " + initial);
        parent.addView(text);
        SeekBar bar = new SeekBar(this);
        bar.setMax(max);
        bar.setProgress(initial);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int value, boolean fromUser) {
                text.setText(label + ": " + value);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        parent.addView(bar);
        return bar;
    }

    // VIA protocol 12 (v3): custom value SET, RGB Matrix channel 3.
    private void sendRgbValue(int valueId, int value) {
        byte[] packet = new byte[32];
        packet[0] = 0x07;
        packet[1] = 0x03;
        packet[2] = (byte) valueId;
        packet[3] = (byte) value;
        sendRgbPacket(packet, "Ajuste RGB enviado.");
    }

    private void sendRgbColor(int hue, int saturation) {
        byte[] packet = new byte[32];
        packet[0] = 0x07;
        packet[1] = 0x03;
        packet[2] = 0x04;
        packet[3] = (byte) hue;
        packet[4] = (byte) saturation;
        sendRgbPacket(packet, "Cor enviada ao teclado.");
    }

    private void saveRgbSettings() {
        byte[] packet = new byte[32];
        packet[0] = 0x09;
        packet[1] = 0x03;
        sendRgbPacket(packet, "Pedido de salvamento RGB enviado.");
    }

    private void sendRgbPacket(byte[] packet, String successMessage) {
        UsbDevice target = null;
        for (UsbDevice device : usbManager.getDeviceList().values()) {
            if (device.getVendorId() == R75_VENDOR_ID
                    && device.getProductId() == R75_PRODUCT_ID) {
                target = device;
                break;
            }
        }
        if (target == null || !usbManager.hasPermission(target)) {
            statusView.setText(target == null ? "R75 não encontrado." : "Permissão USB necessária.");
            return;
        }

        UsbInterface intf = null;
        for (int i = 0; i < target.getInterfaceCount(); i++) {
            UsbInterface candidate = target.getInterface(i);
            if (candidate.getInterfaceClass() == 3 && candidate.getEndpointCount() >= 2) {
                intf = candidate;
                break;
            }
        }
        if (intf == null) {
            statusView.setText("Interface VIA não encontrada.");
            return;
        }

        UsbEndpoint in = null, out = null;
        for (int i = 0; i < intf.getEndpointCount(); i++) {
            UsbEndpoint ep = intf.getEndpoint(i);
            if (ep.getType() == UsbConstants.USB_ENDPOINT_XFER_INT) {
                if (ep.getDirection() == UsbConstants.USB_DIR_IN) in = ep;
                if (ep.getDirection() == UsbConstants.USB_DIR_OUT) out = ep;
            }
        }
        UsbDeviceConnection connection = usbManager.openDevice(target);
        if (connection == null) {
            statusView.setText("Não foi possível abrir o teclado.");
            return;
        }
        try {
            if (in == null || out == null || !connection.claimInterface(intf, true)) {
                statusView.setText("Não foi possível reservar a interface VIA.");
                return;
            }
            int sent = connection.bulkTransfer(out, packet, packet.length, 1000);
            if (sent == packet.length) {
                byte[] response = new byte[32];
                int received = connection.bulkTransfer(in, response, response.length, 1200);
                statusView.setText(successMessage + " TX: " + sent + " bytes; RX: " + received + " bytes.");
                devicesView.setText("Comando enviado: " + String.format("%02X", packet[0])
                        + "\nResposta: " + (received > 0 ? bytesToHex(response, received) : "sem resposta"));
            } else {
                statusView.setText("Falha ao enviar comando RGB. Retorno: " + sent);
            }
            connection.releaseInterface(intf);
        } catch (Exception e) {
            statusView.setText("Erro USB: " + e.getMessage());
        } finally {
            connection.close();
        }
    }

    private String bytesToHex(byte[] data, int length) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < length; i++) out.append(String.format("%02X ", data[i] & 0xFF));
        return out.toString();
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
