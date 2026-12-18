package com.guodong.android.system.permission.remote

import android.os.Parcel
import android.os.Parcelable

data class RemoteNetworkAddress(
    val ipAssignment: Int,
    val address: String,
    val netmask: String,
    val gateway: String,
    val dns1: String,
    val dns2: String?,
) : Parcelable {

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeInt(ipAssignment)
        dest.writeString(address)
        dest.writeString(netmask)
        dest.writeString(gateway)
        dest.writeString(dns1)
        dest.writeString(dns2)
    }

    override fun describeContents(): Int = 0

    companion object {
        @JvmField
        val CREATOR = object : Parcelable.Creator<RemoteNetworkAddress> {
            override fun createFromParcel(source: Parcel): RemoteNetworkAddress {
                return RemoteNetworkAddress(
                    ipAssignment = source.readInt(),
                    address = source.readString().orEmpty(),
                    netmask = source.readString().orEmpty(),
                    gateway = source.readString().orEmpty(),
                    dns1 = source.readString().orEmpty(),
                    dns2 = source.readString(),
                )
            }

            override fun newArray(size: Int): Array<RemoteNetworkAddress?> {
                return arrayOfNulls(size)
            }
        }
    }
}
