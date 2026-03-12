function HUDPanel({ children }) {

    return (

        <div className="relative p-[2px] rounded-xl bg-gradient-to-r from-purple-500 via-pink-500 to-purple-500 animate-pulse">

            <div className="bg-gray-900/90 backdrop-blur-md rounded-xl p-6">

                {children}

            </div>

        </div>

    )

}

export default HUDPanel