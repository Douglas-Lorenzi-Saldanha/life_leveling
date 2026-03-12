function AttributeBar({ label, value }) {

    const percentage = (value / 20) * 100

    return (
        <div className="w-full mb-4">

            <div className="flex justify-between mb-1">
                <span>{label}</span>
                <span>{value}/20</span>
            </div>

            <div className="w-full bg-gray-700 h-4 rounded">

                <div
                    className="bg-green-500 h-4 rounded"
                    style={{ width: `${percentage}%` }}
                />

            </div>

        </div>
    )
}

export default AttributeBar