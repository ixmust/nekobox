package moe.matsuri.nb4a.proxy.cns;

import androidx.annotation.NonNull;

import com.esotericsoftware.kryo.io.ByteBufferInput;
import com.esotericsoftware.kryo.io.ByteBufferOutput;

import org.jetbrains.annotations.NotNull;

import io.nekohasekai.sagernet.fmt.AbstractBean;
import io.nekohasekai.sagernet.fmt.KryoConverters;

public class CnsBean extends AbstractBean {

    public String key;
    public String password;
    public String flag;
    public Boolean udp;
    public String headers;
    public String fallbackIPv4;

    @Override
    public void initializeDefaultValues() {
        if (serverPort == null) serverPort = 23333;
        super.initializeDefaultValues();
        if (key == null || key.isEmpty()) key = "Meng";
        if (password == null) password = "";
        if (flag == null || flag.isEmpty()) flag = "httpUDP";
        if (udp == null) udp = false;
        if (headers == null) headers = "";
        if (fallbackIPv4 == null) fallbackIPv4 = "";
    }

    @Override
    public String network() {
        return udp != null && udp ? "tcp,udp" : "tcp";
    }

    @Override
    public void serialize(ByteBufferOutput output) {
        output.writeInt(1);
        super.serialize(output);
        output.writeString(key != null && !key.isEmpty() ? key : "Meng");
        output.writeString(password != null ? password : "");
        output.writeString(flag != null && !flag.isEmpty() ? flag : "httpUDP");
        output.writeBoolean(udp != null && udp);
        output.writeString(headers != null ? headers : "");
        output.writeString(fallbackIPv4 != null ? fallbackIPv4 : "");
    }

    @Override
    public void deserialize(ByteBufferInput input) {
        int ver = input.readInt();
        super.deserialize(input);
        if (ver >= 0) {
            key = input.readString();
            password = input.readString();
            flag = input.readString();
            udp = input.readBoolean();
            headers = input.readString();
            fallbackIPv4 = ver >= 1 ? input.readString() : "";
        }
    }

    @NotNull
    @Override
    public CnsBean clone() {
        return KryoConverters.deserialize(new CnsBean(), KryoConverters.serialize(this));
    }

    public static final Creator<CnsBean> CREATOR = new CREATOR<CnsBean>() {
        @NonNull
        @Override
        public CnsBean newInstance() {
            return new CnsBean();
        }

        @Override
        public CnsBean[] newArray(int size) {
            return new CnsBean[size];
        }
    };
}
